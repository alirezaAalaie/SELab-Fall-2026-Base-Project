import { describe, expect, it } from 'vitest';
import {
  assignmentStatusLabel,
  courseStatusLabel,
  formatDateTime,
  gradeLabel,
  roleLabel,
} from '../../frontend/src/format.js';

describe('formatDateTime', () => {
  it('returns em dash for empty, null, undefined, or falsy values', () => {
    expect(formatDateTime(null)).toBe('—');
    expect(formatDateTime(undefined)).toBe('—');
    expect(formatDateTime('')).toBe('—');
    expect(formatDateTime(0)).toBe('—');
  });

  it('returns em dash for invalid date strings', () => {
    expect(formatDateTime('not-a-date')).toBe('—');
    expect(formatDateTime('2025-99-99')).toBe('—');
  });

  it('formats a Date instance with zero-padded components', () => {
    const date = new Date(2025, 0, 5, 3, 7);
    expect(formatDateTime(date)).toBe('2025-01-05 03:07');
  });

  it('formats double-digit date components accurately', () => {
    const date = new Date(2026, 11, 26, 15, 42);
    expect(formatDateTime(date)).toBe('2026-12-26 15:42');
  });

  it('formats ISO strings using local time components', () => {
    const iso = '2026-04-09T08:05:00Z';
    const parsed = new Date(iso);
    const pad = (n) => String(n).padStart(2, '0');
    const expected = `${parsed.getFullYear()}-${pad(parsed.getMonth() + 1)}-${pad(parsed.getDate())} `
      + `${pad(parsed.getHours())}:${pad(parsed.getMinutes())}`;
    expect(formatDateTime(iso)).toBe(expected);
  });
});

describe('courseStatusLabel', () => {
  it('maps PUBLISHED to Persian published label', () => {
    expect(courseStatusLabel('PUBLISHED')).toBe('منتشرشده');
  });

  it('maps DRAFT and other values to Persian draft label', () => {
    expect(courseStatusLabel('DRAFT')).toBe('پیش‌نویس');
    expect(courseStatusLabel('UNKNOWN')).toBe('پیش‌نویس');
    expect(courseStatusLabel(null)).toBe('پیش‌نویس');
    expect(courseStatusLabel(undefined)).toBe('پیش‌نویس');
  });
});

describe('assignmentStatusLabel', () => {
  it('maps PUBLISHED to Persian published label', () => {
    expect(assignmentStatusLabel('PUBLISHED')).toBe('منتشرشده');
  });

  it('maps DRAFT and other values to Persian draft label', () => {
    expect(assignmentStatusLabel('DRAFT')).toBe('پیش‌نویس');
    expect(assignmentStatusLabel('')).toBe('پیش‌نویس');
    expect(assignmentStatusLabel(undefined)).toBe('پیش‌نویس');
  });
});

describe('roleLabel', () => {
  it('maps INSTRUCTOR to professor label', () => {
    expect(roleLabel('INSTRUCTOR')).toBe('استاد');
  });

  it('maps STUDENT and other values to student label', () => {
    expect(roleLabel('STUDENT')).toBe('دانشجو');
    expect(roleLabel('ADMIN')).toBe('دانشجو');
    expect(roleLabel(null)).toBe('دانشجو');
  });
});

describe('gradeLabel', () => {
  it('returns ungraded label for null and undefined', () => {
    expect(gradeLabel(null, null)).toBe('نمره‌داده‌نشده');
    expect(gradeLabel(undefined, 'A')).toBe('نمره‌داده‌نشده');
  });

  it('formats zero grade as a valid numeric grade', () => {
    expect(gradeLabel(0, null)).toBe('0');
    expect(gradeLabel(0, 'F')).toBe('0 (F)');
  });

  it('formats numeric grades with and without letter', () => {
    expect(gradeLabel(18.5)).toBe('18.5');
    expect(gradeLabel(15, '')).toBe('15');
    expect(gradeLabel(19, 'A')).toBe('19 (A)');
  });
});
