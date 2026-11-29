# BDD Experiment Analysis

This document analyzes the existing Gherkin feature files and step definitions in:

- `backend/src/test/experiments/bdd/resources/features/assignment_submission_review.feature`
- `backend/src/test/experiments/bdd/resources/features/submission_checks.feature`
- `backend/src/test/experiments/bdd/java/ir/ac/sharif/selab/bdd/steps/AssignmentSteps.java`
- `backend/src/test/experiments/bdd/java/ir/ac/sharif/selab/bdd/steps/SubmissionChecksSteps.java`

---

## 1. Problems in `submission_checks.feature`

### 1.1 Misuse of `Background`
- **Problem:** The `Background` includes `And the instructor has already graded a submission with 14 and feedback "قابل قبول"`. Only `Report counts after grading` uses this pre-graded submission; the other four scenarios (`Submitting through the answer box`, `Student submits and instructor grades in one go`, `Successful request`, and `Submission via endpoint`) do not need a second student or a pre-graded submission.
- **Impact:** Creates hidden coupling, unnecessary database setup for unrelated scenarios, and obscures the real preconditions of `Report counts after grading`.

### 1.2 `Scenario: Submitting through the answer box` — Imperative UI wording and disconnected glue
- **Problem:** Steps describe UI mechanics (`Given I am on the assignment page`, `When I paste "پاسخ من" into the answer box`, `And I press the submit button`, `Then I should see the message "پاسخ با موفقیت ثبت شد"`) instead of domain behavior.
- **Impact:** In `SubmissionChecksSteps.java`, `iAmOnTheAssignmentPage()` is a no-op, `iPasteIntoTheAnswerBox` only stores a field, and `iShouldSeeTheMessage(String message)` ignores the `message` argument completely. The scenario claims to verify UI feedback that is never actually tested.

### 1.3 `Scenario: Student submits and instructor grades in one go` — Multiple behaviors in one scenario
- **Problem:** A single `When` step combines two distinct actions by two different actors (`When the student submits a text answer and the instructor grades it with 15 and feedback "خوب"`), and the `Then` steps assert both grading results and report visibility (`And the report shows a submission`).
- **Impact:** Violates single-responsibility per scenario. If either submission, grading, or listing fails, the scenario mixes multiple causes.

### 1.4 `Scenario: Successful request` — Vague action and vague outcome
- **Problem:** `When the student posts a text answer` and `Then the request is successful` do not state an observable domain outcome.
- **Impact:** The step definition only checks `assertThat(state.submission).isNotNull()`, which does not verify that the answer content was persisted or is visible to the student/instructor.

### 1.5 `Scenario: Report counts after grading` — Hidden precondition and inaccurate assertion wording
- **Problem:** The scenario has no `Given` of its own and silently depends on `Background` having created a second student and graded a submission. Moreover, `Then the course report shows one graded submission` is misleading: `ReportService.overview` reports total `submissionCount` and `rate` per assignment, not specifically graded submissions, and the glue only checks `item.submissionCount() == 1L`.

### 1.6 `Scenario: Submission via endpoint` — Implementation details in steps
- **Problem:** `When I post to "/api/assignments/{id}/submissions" with JSON field "content"` and `Then the response contains the created submission` expose HTTP URLs, verbs, and JSON field names in Gherkin.
- **Impact:** Couples the specification to transport details, and `iPostToEndpointWithJsonField` ignores both `endpoint` and `field` parameters, calling `SubmissionService.submit` directly.

---

## 2. Observations on `assignment_submission_review.feature`

- The `Background` (`Given a published course with an enrolled student and a published assignment`) is genuinely shared by all scenarios.
- `Scenario: Student submits a link answer` only checks repository storage and does not verify that the submitted link is visible in the instructor's review list or matches the submitted URL.
- `Scenario Outline: Instructor reviews a submission and the student sees the result` has **weak data variation** (only two examples: grade `16 -> ب` and `9 -> و`), leaving the remaining `GradeScale` boundaries (`الف`, `ج`, `د`, `ه`) untested.

---

## 3. Refactoring Plan

1. **Keep `Background` minimal:** Only put `Given a published course with an enrolled student and a published assignment` in `Background` when every scenario in the feature genuinely requires it.
2. **Declarative `Given`/`When`/`Then`:** Rewrite all UI-centric, HTTP-centric, multi-behavior, and vague scenarios into single-action, domain-focused scenarios with observable outcomes.
3. **Remove dead/fake glue:** Replace ignored parameters and no-op steps in `SubmissionChecksSteps.java` with clean, accurate step definitions that verify real domain state.
4. **Strengthen data variation and coverage:** Expand the `GradeScale` examples where appropriate and add new scenario(s) for important submission rules (such as updating an ungraded submission and rejecting edits to an already-graded submission, or verifying course report submission counts and rates).
