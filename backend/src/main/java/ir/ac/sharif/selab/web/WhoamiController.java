package ir.ac.sharif.selab.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/whoami")
public class WhoamiController {

    private static final long MAX_DELAY_MS = 10_000L;

    @GetMapping
    public WhoamiResponse whoami(@RequestParam(defaultValue = "0") long delayMs) {
        if (delayMs < 0) {
            throw new BadRequestException("مقدار delayMs نباید منفی باشد");
        }
        long effectiveDelay = Math.min(delayMs, MAX_DELAY_MS);
        if (effectiveDelay > 0) {
            try {
                Thread.sleep(effectiveDelay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return new WhoamiResponse(resolveInstance(), resolveVersion(), effectiveDelay, Instant.now().toString());
    }

    private String resolveVersion() {
        String envVersion = System.getenv("APP_VERSION");
        if (envVersion != null && !envVersion.isBlank()) {
            return envVersion.trim();
        }
        return "dev";
    }

    private String resolveInstance() {
        String envHost = System.getenv("HOSTNAME");
        if (envHost != null && !envHost.isBlank()) {
            return envHost;
        }
        try {
            String hostName = InetAddress.getLocalHost().getHostName();
            if (hostName != null && !hostName.isBlank()) {
                return hostName;
            }
        } catch (UnknownHostException ignored) {
            // Fall through to "unknown".
        }
        return "unknown";
    }

    public record WhoamiResponse(String instance, String version, long delayMs, String timestamp) {
    }
}
