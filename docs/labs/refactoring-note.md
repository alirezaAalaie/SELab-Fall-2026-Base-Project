# Refactoring Design Note

## Scope

Refactored `SubmissionService.java` and `AssignmentService.java` without altering any observable behavior, HTTP status codes, Persian error messages, or domain outcomes.

## Problems Identified

### `SubmissionService`
1. **Low cohesion / God method in `submit`**: A single 49-line method mixed publication checks, enrollment verification, input trimming/validation, deadline enforcement, and upsert persistence.
2. **Repeated string trimming and magic numbers**: `content.trim()` and `url.trim()` were evaluated multiple times across validation and persistence, and domain limits (`5000`, `2000`, `0`, `20`) were embedded as raw literals.
3. **Duplicated enrollment check and DTO mapping**: Enrollment verification (`ForbiddenException("ابتدا در این درس ثبت‌نام کنید")`) was duplicated between `submit` and `listForAssignment`, and the `.stream().map(this::toDto).toList()` pipeline was duplicated across both branches of `listForAssignment`.

### `AssignmentService`
1. **Duplicated ownership check**: `listForCourse` manually checked `course.getInstructor().getId().equals(user.getId())` instead of reusing `DemoUserResolver.requireOwner`.
2. **Over-parameterized and partially dead `visible` helper**: `visible(assignment, user, instructorView, enrolled, course)` took 5 arguments and contained a redundant instructor-ownership check that `listForCourse` had already enforced.
3. **Mixed responsibilities in `get` and `publish`**: Access/visibility rules and publishability preconditions were inlined inside service entry points, and `listForCourse` queried assignments even when a student was not enrolled or the course was not published.

## Refactorings Applied

### `SubmissionService`
- **Constants for domain limits**: Extracted `MAX_CONTENT_LENGTH`, `MAX_URL_LENGTH`, `MIN_GRADE`, and `MAX_GRADE`.
- **Single-responsibility helpers & value object**:
  - Added a private `NormalizedAnswer(String content, String url)` record and `trimToNull(String)` helper.
  - Extracted `normalizeAndValidateAnswer`, `requirePublished`, `requireEnrolled`, `requireBeforeDeadline`, `saveOrUpdateSubmission`, `findVisibleSubmissions`, and `validateGrade`.
  - Preserved the exact validation order so exception precedence and Persian messages remain identical.
- **Unified DTO mapping**: `listForAssignment` now delegates query selection to `findVisibleSubmissions` and maps once.

### `AssignmentService`
- **Reuse of `DemoUserResolver.requireOwner`**: Replaced the manual instructor ownership check in `listForCourse`.
- **Simplified visibility & access checks**:
  - Replaced the 5-parameter `visible` method with clear role-based branches in `listForCourse` (early-returning `List.of()` when a student cannot see any assignments in the course).
  - Extracted `requireAccess`, `validatePublishable`, `isPublishedForStudents`, `isEnrolled`, and `trimOrNull` to keep `get`, `create`, and `publish` concise and readable.
