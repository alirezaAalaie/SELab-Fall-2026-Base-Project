package ir.ac.sharif.selab.bdd.steps;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import ir.ac.sharif.selab.bdd.BddFixtures;
import ir.ac.sharif.selab.bdd.ScenarioState;
import ir.ac.sharif.selab.service.ReportService;
import ir.ac.sharif.selab.service.SubmissionService;
import ir.ac.sharif.selab.web.dto.AssignmentRateDto;
import ir.ac.sharif.selab.web.dto.CourseReportDto;
import ir.ac.sharif.selab.web.dto.GradeRequest;
import ir.ac.sharif.selab.web.dto.SubmissionDto;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

public class SubmissionChecksSteps {

    @Autowired
    private ScenarioState state;

    @Autowired
    private BddFixtures fixtures;

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private ReportService reportService;

    @Given("another enrolled student has submitted an answer for the assignment")
    public void anotherEnrolledStudentHasSubmittedAnAnswer() {
        state.otherStudent = fixtures.student();
        fixtures.enroll(state.course, state.otherStudent);
        fixtures.submission(state.assignment, state.otherStudent, "پاسخ دانشجوی دوم", null);
    }

    @Given("the student has submitted the text answer {string}")
    public void studentHasSubmittedSpecificTextAnswer(String content) {
        studentSubmitsSpecificTextAnswer(content);
    }

    @Given("the instructor has graded the submission with {int} and feedback {string}")
    public void instructorHasGradedSubmission(int grade, String feedback) {
        state.submission = submissionService.grade(
                state.submission.id(),
                state.instructor.getId(),
                new GradeRequest(grade, feedback));
    }

    @When("the student submits the text answer {string}")
    public void studentSubmitsSpecificTextAnswer(String content) {
        state.submission = submissionService.submit(
                state.assignment.getId(),
                state.student.getId(),
                content,
                null);
    }

    @When("the student attempts to submit the text answer {string}")
    public void studentAttemptsToSubmitTextAnswer(String content) {
        state.lastException = null;
        try {
            submissionService.submit(
                    state.assignment.getId(),
                    state.student.getId(),
                    content,
                    null);
        } catch (Exception ex) {
            state.lastException = ex;
        }
    }

    @When("the instructor attempts to grade the submission with {int} and feedback {string}")
    public void instructorAttemptsToGradeSubmission(int grade, String feedback) {
        state.lastException = null;
        try {
            submissionService.grade(
                    state.submission.id(),
                    state.instructor.getId(),
                    new GradeRequest(grade, feedback));
        } catch (Exception ex) {
            state.lastException = ex;
        }
    }

    @Then("the student's latest submission has text {string}")
    public void studentsLatestSubmissionHasText(String expectedContent) {
        SubmissionDto visible = submissionService.mySubmissions(state.student.getId()).stream()
                .filter(item -> item.assignmentId().equals(state.assignment.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(visible.content()).isEqualTo(expectedContent);
    }

    @Then("the submission is rejected with message {string}")
    @Then("the grading is rejected with message {string}")
    public void operationIsRejectedWithMessage(String expectedMessage) {
        assertThat(state.lastException).isNotNull();
        assertThat(state.lastException.getMessage()).isEqualTo(expectedMessage);
    }

    @When("the instructor views the course report")
    public void instructorViewsCourseReport() {
        state.report = reportService.overview(state.instructor.getId());
    }

    @Then("the course report shows {long} submission for the assignment")
    public void courseReportShowsSubmissionsForAssignment(long expectedCount) {
        AssignmentRateDto assignmentRate = findAssignmentRate();
        assertThat(assignmentRate.submissionCount()).isEqualTo(expectedCount);
    }

    @Then("the assignment submission rate is {double} percent")
    public void assignmentSubmissionRateIs(double expectedRate) {
        AssignmentRateDto assignmentRate = findAssignmentRate();
        assertThat(assignmentRate.ratePercent()).isEqualTo(expectedRate);
    }

    private AssignmentRateDto findAssignmentRate() {
        CourseReportDto report = state.report.stream()
                .filter(item -> item.courseId().equals(state.course.getId()))
                .findFirst()
                .orElseThrow();
        return report.assignments().stream()
                .filter(item -> item.assignmentId().equals(state.assignment.getId()))
                .findFirst()
                .orElseThrow();
    }
}
