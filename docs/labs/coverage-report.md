# Coverage and Mutation Testing Experiment Report

## Scope

- Production classes under test:
  - `backend/src/main/java/ir/ac/sharif/selab/service/SubmissionService.java`
  - `backend/src/main/java/ir/ac/sharif/selab/service/ReportService.java`
- Coverage test suite:
  - `backend/src/test/experiments/coverage/java/ir/ac/sharif/selab/coverage/GradingReportSmokeTest.java` (baseline, 4 tests)
  - `backend/src/test/experiments/coverage/java/ir/ac/sharif/selab/coverage/SubmissionAndReportCoverageTest.java` (added, 13 tests)
  - `backend/src/test/experiments/coverage/java/ir/ac/sharif/selab/coverage/SubmissionServiceNullDueAtTest.java` (added, 1 test)

## JaCoCo Coverage Results

Measured with `jacoco-maven-plugin` (`0.8.12`) via `./mvnw -Pcoverage test` (`target/site/jacoco/jacoco.csv`).

### Baseline (4 tests)

| Class | Lines Covered / Total | Line Coverage | Branches Covered / Total | Branch Coverage |
| --- | --- | --- | --- | --- |
| `SubmissionService` | 30 / 77 | 38.96% | 3 / 54 | 5.56% |
| `ReportService` | 29 / 30 | 96.67% | 6 / 8 | 75.00% |
| **Combined Scope** | **59 / 107** | **55.14%** | **9 / 62** | **14.52%** |

### After Expanding Tests (18 tests)

| Class | Lines Covered / Total | Line Coverage | Branches Covered / Total | Branch Coverage |
| --- | --- | --- | --- | --- |
| `SubmissionService` | 77 / 77 | 100.00% | 54 / 54 | 100.00% |
| `ReportService` | 30 / 30 | 100.00% | 8 / 8 | 100.00% |
| **Combined Scope** | **107 / 107** | **100.00%** | **62 / 62** | **100.00%** |

## PIT Mutation Testing Results

Configured `pitest-maven` (`1.19.0`) with `pitest-junit5-plugin` (`1.2.3`) in the `coverage` profile targeting `ir.ac.sharif.selab.service.SubmissionService` and `ir.ac.sharif.selab.service.ReportService`, executed via `./mvnw -Pcoverage test-compile org.pitest:pitest-maven:mutationCoverage`:

- **Line Coverage (mutated classes):** 107 / 107 (100%)
- **Mutants Generated:** 49
- **Mutants Killed:** 49
- **Mutants Survived:** 0
- **Mutations with No Coverage:** 0
- **Mutation Score:** 100% (Test strength: 100%)

### Breakdown by Mutator

| Mutator | Generated | Killed | Survived | Score |
| --- | --- | --- | --- | --- |
| `ConditionalsBoundaryMutator` | 4 | 4 | 0 | 100% |
| `VoidMethodCallMutator` | 4 | 4 | 0 | 100% |
| `NullReturnValsMutator` | 5 | 5 | 0 | 100% |
| `MathMutator` | 3 | 3 | 0 | 100% |
| `EmptyObjectReturnValsMutator` | 4 | 4 | 0 | 100% |
| `NegateConditionalsMutator` | 29 | 29 | 0 | 100% |

## Summary of Covered Paths

- `SubmissionService.submit`: unpublished assignment/course rejection, unenrolled student & instructor rejection, blank/both content+url validation, content 5000-char boundary & trimming, URL `http://`/`https://` & 2000-char boundary, past due date & null due date handling, updating ungraded submissions (text <-> URL), and rejecting updates to graded submissions (`ConflictException`).
- `SubmissionService.listForAssignment`: owner instructor listing all submissions, non-owner instructor rejection, enrolled student seeing only their own submission, and unenrolled student rejection.
- `SubmissionService.grade` & `mySubmissions`: missing submission (`NotFoundException`), non-instructor/non-owner rejection, null/`< 0`/`> 20` grade rejection, `0` and `20` boundary grades, DTO field population, and instructor rejection on `mySubmissions`.
- `ReportService.overview`: student visibility (published courses only), zero-enrollment `0.0` rate guard, and percentage rounding (`33.33`).
