# Design Patterns Note

This note documents the abstractions introduced in `AnnouncementService.java` and `GradeScale.java` while preserving all public behavior, Persian response text, and regression tests.

## 1. `AnnouncementService` — Audience Resolution Strategy

- **Abstraction**: `AnnouncementService.AudienceStrategy` (with `AudienceSummary(int count, String summary)` and default implementation `EnrolledStudentsAudienceStrategy`), plus a private `toDto(Announcement)` mapper to remove duplication between `list` and `publish`.
- **What varies**: How an announcement's target audience is selected, ordered, counted, and formatted into a human-readable Persian summary string (e.g., all enrolled students sorted by name, or in the future, filtered cohorts or alternative summary formats).
- **What stays fixed**: The `publish` orchestration flow—instructor/ownership authorization, course `PUBLISHED` status check, title/body validation, persisting the `Announcement` entity, and returning `AnnouncementDto`.
- **Why this structure fits**: Extracting `AudienceStrategy` as a package-private nested interface with a `@Autowired` default constructor (and a package-private constructor for injecting an alternative strategy) decouples audience-formatting rules from transaction and authorization logic without creating unnecessary top-level files or Spring configuration complexity.

## 2. `GradeScale` — Threshold-Based Grading Policy Strategy

- **Abstraction**: `GradeScale.GradingPolicy` (with `ThresholdBand(int minInclusive, String letter)` and `ThresholdGradingPolicy`).
- **What varies**: The numeric bounds (`0..20`), invalid-grade label (`"نامعتبر"`), and the ordered threshold-to-letter mapping (`18→الف`, `16→ب`, `14→ج`, `12→د`, `10→ه`, `0→و`).
- **What stays fixed**: `GradeScale.letterFor(Integer)` handling `null` inputs by returning `null` and delegating non-null grades to the configured `GradingPolicy`.
- **Why this structure fits**: Replacing the hardcoded `if / else if` ladder with a Strategy (`GradingPolicy`) backed by a declarative list of `ThresholdBand` records makes the grading scale explicit, data-driven, and easy to swap or test via the package-private constructor, while avoiding speculative patterns (such as factories or builders) that the current behavior does not need.
