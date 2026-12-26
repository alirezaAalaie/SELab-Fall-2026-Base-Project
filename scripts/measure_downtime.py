#!/usr/bin/env python3
"""Measure HTTP availability and downtime during a deployment window.

Uses only the Python standard library. Polls a target endpoint (default:
http://127.0.0.1:8080/api/whoami) at a fixed rate strictly below the Nginx
10r/s rate limit, logs every probe to CSV, and emits a summary report.
"""

from __future__ import annotations

import argparse
import csv
import json
import signal
import sys
import time
import urllib.error
import urllib.request
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

_STOP_REQUESTED = False


def _handle_signal(signum: int, _frame: object) -> None:
    global _STOP_REQUESTED
    _STOP_REQUESTED = True


def _utc_now_iso(epoch_ms: int) -> str:
    return (
        datetime.fromtimestamp(epoch_ms / 1000.0, tz=timezone.utc)
        .isoformat(timespec="milliseconds")
        .replace("+00:00", "Z")
    )


def _extract_version(body: bytes) -> str:
    if not body:
        return ""
    try:
        payload = json.loads(body.decode("utf-8", errors="replace"))
    except (json.JSONDecodeError, UnicodeDecodeError):
        return ""
    if isinstance(payload, dict):
        val = payload.get("version")
        return str(val) if val is not None else ""
    return ""


def _probe_once(url: str, timeout: float) -> dict[str, object]:
    start_ms = int(time.time() * 1000)
    t0 = time.monotonic()
    status_code = ""
    version = ""
    ok = False
    error = ""

    req = urllib.request.Request(url, method="GET", headers={"Accept": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            status_code = resp.getcode()
            body = resp.read()
            version = _extract_version(body)
            ok = status_code == 200
            if not ok:
                error = f"HTTP {status_code}"
    except urllib.error.HTTPError as exc:
        status_code = exc.code
        error = f"HTTPError {exc.code}: {exc.reason}"
        try:
            exc.read()
        except Exception:
            pass
    except urllib.error.URLError as exc:
        error = f"URLError: {exc.reason}"
    except TimeoutError:
        error = "TimeoutError"
    except OSError as exc:
        error = f"{type(exc).__name__}: {exc}"

    latency_ms = round((time.monotonic() - t0) * 1000.0, 2)
    return {
        "timestamp_iso": _utc_now_iso(start_ms),
        "epoch_ms": start_ms,
        "status_code": status_code,
        "version": version,
        "latency_ms": latency_ms,
        "ok": "true" if ok else "false",
        "error": error,
        "_ok_bool": ok,
    }


def _compute_summary(
    rows: list[dict[str, object]],
    url: str,
    rate: float,
    timeout: float,
    window_start_ms: int,
    window_end_ms: int,
) -> dict[str, object]:
    interval_s = 1.0 / rate
    total = len(rows)
    failures = [r for r in rows if not r["_ok_bool"]]
    successes = [r for r in rows if r["_ok_bool"]]
    failure_count = len(failures)
    success_count = len(successes)
    failure_pct = round((failure_count / total) * 100.0, 2) if total else 0.0

    window_duration_s = round(max(0, window_end_ms - window_start_ms) / 1000.0, 3)

    first_failure = failures[0] if failures else None
    last_failure = failures[-1] if failures else None
    first_recovery = None
    if first_failure is not None:
        first_fail_ms = int(first_failure["epoch_ms"])  # type: ignore[arg-type]
        for r in successes:
            if int(r["epoch_ms"]) > first_fail_ms:  # type: ignore[arg-type]
                first_recovery = r
                break

    if first_failure is None:
        estimated_downtime_s = 0.0
        note = (
            f"No failures observed; downtime is bounded below by the sampling "
            f"interval (~{interval_s:.3f}s at {rate:.2f} req/s)."
        )
    elif first_recovery is not None:
        estimated_downtime_s = round(
            (int(first_recovery["epoch_ms"]) - int(first_failure["epoch_ms"])) / 1000.0,  # type: ignore[arg-type]
            3,
        )
        note = (
            f"Measured from first failure to first subsequent HTTP 200 "
            f"(sampling resolution ~{interval_s:.3f}s)."
        )
    else:
        estimated_downtime_s = round(
            max(0, window_end_ms - int(first_failure["epoch_ms"])) / 1000.0,  # type: ignore[arg-type]
            3,
        )
        note = "Service did not recover before measurement stopped."

    latencies = [float(r["latency_ms"]) for r in rows]  # type: ignore[arg-type]
    status_counts = Counter(
        str(r["status_code"]) if r["status_code"] != "" else "CONN_ERROR" for r in rows
    )
    distinct_versions = sorted({str(r["version"]) for r in rows if r["version"]})

    return {
        "url": url,
        "rate_rps": rate,
        "sampling_interval_s": round(interval_s, 3),
        "timeout_s": timeout,
        "total_requests": total,
        "success_count": success_count,
        "failure_count": failure_count,
        "failure_percent": failure_pct,
        "window_start_iso": _utc_now_iso(window_start_ms),
        "window_end_iso": _utc_now_iso(window_end_ms),
        "window_duration_s": window_duration_s,
        "first_failure_iso": first_failure["timestamp_iso"] if first_failure else None,
        "last_failure_iso": last_failure["timestamp_iso"] if last_failure else None,
        "first_recovery_iso": first_recovery["timestamp_iso"] if first_recovery else None,
        "estimated_downtime_s": estimated_downtime_s,
        "latency_ms_avg": round(sum(latencies) / len(latencies), 2) if latencies else 0.0,
        "latency_ms_max": round(max(latencies), 2) if latencies else 0.0,
        "status_counts": dict(sorted(status_counts.items())),
        "distinct_versions": distinct_versions,
        "note": note,
    }


def _format_summary_text(summary: dict[str, object]) -> str:
    return "\n".join(
        [
            "=== Downtime Measurement Summary ===",
            f"URL:                   {summary['url']}",
            f"Request rate:          {summary['rate_rps']} req/s (interval {summary['sampling_interval_s']}s)",
            f"Per-request timeout:   {summary['timeout_s']}s",
            f"Window:                {summary['window_start_iso']} -> {summary['window_end_iso']} ({summary['window_duration_s']}s)",
            f"Total requests:        {summary['total_requests']}",
            f"Successes / Failures:  {summary['success_count']} / {summary['failure_count']} ({summary['failure_percent']}%)",
            f"First failure:         {summary['first_failure_iso'] or 'none'}",
            f"Last failure:          {summary['last_failure_iso'] or 'none'}",
            f"First recovery:        {summary['first_recovery_iso'] or 'none'}",
            f"Estimated downtime:    {summary['estimated_downtime_s']}s",
            f"Latency avg / max:     {summary['latency_ms_avg']}ms / {summary['latency_ms_max']}ms",
            f"Status counts:         {json.dumps(summary['status_counts'])}",
            f"Distinct versions:     {json.dumps(summary['distinct_versions'])}",
            f"Note:                  {summary['note']}",
        ]
    )


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Poll an HTTP endpoint and record downtime metrics to CSV and summary."
    )
    parser.add_argument(
        "--url",
        default="http://127.0.0.1:8080/api/whoami",
        help="Target URL to poll (default: http://127.0.0.1:8080/api/whoami)",
    )
    parser.add_argument(
        "--rate",
        type=float,
        default=4.0,
        help="Target request rate in req/s, kept below Nginx 10r/s limit (default: 4.0)",
    )
    parser.add_argument(
        "--timeout",
        type=float,
        default=2.0,
        help="Per-request timeout in seconds (default: 2.0)",
    )
    parser.add_argument(
        "--stop-file",
        default=None,
        help="Stop polling once this file exists",
    )
    parser.add_argument(
        "--duration",
        type=float,
        default=None,
        help="Optional maximum measurement duration in seconds (safety cap)",
    )
    parser.add_argument(
        "--output",
        default="downtime.csv",
        help="Output CSV file path (default: downtime.csv)",
    )
    parser.add_argument(
        "--summary",
        default=None,
        help="Optional summary output path (.json for JSON, otherwise plain text)",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    if args.rate <= 0:
        print("Error: --rate must be > 0", file=sys.stderr)
        return 2
    if args.timeout <= 0:
        print("Error: --timeout must be > 0", file=sys.stderr)
        return 2
    if args.duration is not None and args.duration <= 0:
        print("Error: --duration must be > 0", file=sys.stderr)
        return 2
    if args.stop_file is None and args.duration is None:
        print("Error: specify at least one of --stop-file or --duration", file=sys.stderr)
        return 2
    if args.rate >= 10.0:
        print(
            f"Warning: --rate {args.rate} req/s is >= Nginx 10r/s rate limit and may trigger HTTP 429.",
            file=sys.stderr,
        )

    signal.signal(signal.SIGINT, _handle_signal)
    signal.signal(signal.SIGTERM, _handle_signal)

    output_path = Path(args.output)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    stop_path = Path(args.stop_file) if args.stop_file else None

    interval_s = 1.0 / args.rate
    rows: list[dict[str, object]] = []
    fieldnames = [
        "timestamp_iso",
        "epoch_ms",
        "status_code",
        "version",
        "latency_ms",
        "ok",
        "error",
    ]

    window_start_ms = int(time.time() * 1000)
    monotonic_start = time.monotonic()
    next_tick = monotonic_start

    with output_path.open("w", newline="", encoding="utf-8") as csvfile:
        writer = csv.DictWriter(csvfile, fieldnames=fieldnames)
        writer.writeheader()
        csvfile.flush()

        while not _STOP_REQUESTED:
            if stop_path is not None and stop_path.exists():
                break
            if args.duration is not None and (time.monotonic() - monotonic_start) >= args.duration:
                break

            row = _probe_once(args.url, args.timeout)
            rows.append(row)
            writer.writerow({k: row[k] for k in fieldnames})
            csvfile.flush()

            next_tick += interval_s
            now = time.monotonic()
            if next_tick < now:
                # Avoid burst-catching up after slow/timed-out requests (respects rate limit).
                next_tick = now + interval_s
            else:
                remaining = next_tick - now
                sleep_end = now + remaining
                while time.monotonic() < sleep_end and not _STOP_REQUESTED:
                    if stop_path is not None and stop_path.exists():
                        break
                    time.sleep(min(0.05, max(0.0, sleep_end - time.monotonic())))

    window_end_ms = int(time.time() * 1000)
    summary = _compute_summary(
        rows=rows,
        url=args.url,
        rate=args.rate,
        timeout=args.timeout,
        window_start_ms=window_start_ms,
        window_end_ms=window_end_ms,
    )

    text_report = _format_summary_text(summary)
    print(text_report)

    if args.summary:
        summary_path = Path(args.summary)
        summary_path.parent.mkdir(parents=True, exist_ok=True)
        if summary_path.suffix.lower() == ".json":
            summary_path.write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
        else:
            summary_path.write_text(text_report + "\n", encoding="utf-8")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
