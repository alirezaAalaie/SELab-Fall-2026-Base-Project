package ir.ac.sharif.selab.coverage;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.Submission;
import ir.ac.sharif.selab.repository.AssignmentRepository;
import ir.ac.sharif.selab.repository.CourseRepository;
import ir.ac.sharif.selab.service.ReportService;
import ir.ac.sharif.selab.service.SubmissionService;
import ir.ac.sharif.selab.web.BadRequestException;
import ir.ac.sharif.selab.web.ConflictException;
import ir.ac.sharif.selab.web.ForbiddenException;
import ir.ac.sharif.selab.web.NotFoundException;
import ir.ac.sharif.selab.web.dto.AssignmentRateDto;
import ir.ac.sharif.selab.web.dto.CourseReportDto;
import ir.ac.sharif.selab.web.dto.GradeRequest;
import ir.ac.sharif.selab.web.dto.SubmissionDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SubmissionAndReportCoverageTest {

    @Autowired
    private GradeReportFixtures fixtures;

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private CourseRepository courses;

    @Autowired
    private AssignmentRepository assignments;

    private Course draftCourse(AppUser instructor, String code) {
        return courses.save(new Course(code, "درس پیش‌نویس", instructor));
    }

    private Assignment draftAssignment(Course course) {
        return assignments.save(new Assignment(
                course,
                "تکلیف پیش‌نویس",
                "توضیح",
                Instant.now().plus(Duration.ofDays(2))));
    }

    private Assignment assignmentWithDueAt(Course course, Instant dueAt) {
        Assignment assignment = new Assignment(course, "تکلیف زمان‌دار", "توضیح", dueAt);
        assignment.publish();
        return assignments.save(assignment);
    }

    // --- SubmissionService.submit ---

    @Test
    void submitRejectsUnpublishedAssignment() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);
        Assignment draft = draftAssignment(course);

        assertThatThrownBy(() -> submissionService.submit(draft.getId(), student.getId(), "پاسخ", null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void submitRejectsUnpublishedCourse() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course draftCourse = draftCourse(instructor, "DRF101");
        fixtures.enroll(draftCourse, student);
        Assignment publishedInDraftCourse = assignmentWithDueAt(draftCourse, Instant.now().plus(Duration.ofDays(1)));

        assertThatThrownBy(() -> submissionService.submit(
                publishedInDraftCourse.getId(), student.getId(), "پاسخ", null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void submitRejectsUnenrolledStudent() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        Assignment assignment = fixtures.publishedAssignment(course);

        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), student.getId(), "پاسخ", null))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void submitRejectsInstructorCallingSubmit() {
        AppUser instructor = fixtures.instructor();
        Course course = fixtures.publishedCourse(instructor);
        Assignment assignment = fixtures.publishedAssignment(course);

        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), instructor.getId(), "پاسخ", null))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void submitRejectsWhenBothContentAndUrlAreBlankOrBothProvided() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);
        Assignment assignment = fixtures.publishedAssignment(course);

        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), student.getId(), null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), student.getId(), "   ", "   "))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> submissionService.submit(
                assignment.getId(), student.getId(), "پاسخ", "https://example.com"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void submitEnforcesContentLengthBoundary() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);
        Assignment assignment = fixtures.publishedAssignment(course);

        String tooLong = "a".repeat(5001);
        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), student.getId(), tooLong, null))
                .isInstanceOf(BadRequestException.class);

        String exactLimitWithSpaces = "  " + "b".repeat(5000) + "  ";
        SubmissionDto created = submissionService.submit(
                assignment.getId(), student.getId(), exactLimitWithSpaces, null);

        assertThat(created.id()).isNotNull();
        assertThat(created.assignmentId()).isEqualTo(assignment.getId());
        assertThat(created.assignmentTitle()).isEqualTo(assignment.getTitle());
        assertThat(created.studentName()).isEqualTo(student.getFullName());
        assertThat(created.content()).hasSize(5000);
        assertThat(created.url()).isNull();
        assertThat(created.submittedAt()).isNotNull();
        assertThat(created.grade()).isNull();
        assertThat(created.letter()).isNull();
    }

    @Test
    void submitValidatesUrlProtocolAndLengthBoundary() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);
        Assignment assignment = fixtures.publishedAssignment(course);

        assertThatThrownBy(() -> submissionService.submit(
                assignment.getId(), student.getId(), null, "ftp://example.com/file"))
                .isInstanceOf(BadRequestException.class);

        String tooLongUrl = "https://example.com/" + "x".repeat(2000 - "https://example.com/".length() + 1);
        assertThatThrownBy(() -> submissionService.submit(assignment.getId(), student.getId(), null, tooLongUrl))
                .isInstanceOf(BadRequestException.class);

        String exactLimitHttpUrl = "  http://example.com/" + "y".repeat(2000 - "http://example.com/".length()) + "  ";
        SubmissionDto httpCreated = submissionService.submit(
                assignment.getId(), student.getId(), null, exactLimitHttpUrl);
        assertThat(httpCreated.content()).isNull();
        assertThat(httpCreated.url()).hasSize(2000).startsWith("http://");
    }

    @Test
    void submitRejectsPastDueDate() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);

        Assignment pastDue = assignmentWithDueAt(course, Instant.now().minus(Duration.ofMinutes(5)));
        assertThatThrownBy(() -> submissionService.submit(pastDue.getId(), student.getId(), "پاسخ", null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void submitUpdatesUngradedSubmissionAndRejectsUpdatingGradedOne() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(instructor);
        fixtures.enroll(course, student);
        Assignment assignment = fixtures.publishedAssignment(course);

        SubmissionDto first = submissionService.submit(assignment.getId(), student.getId(), "  نسخه اول  ", null);
        SubmissionDto updatedToUrl = submissionService.submit(
                assignment.getId(), student.getId(), null, "  https://example.com/v2  ");

        assertThat(updatedToUrl.id()).isEqualTo(first.id());
        assertThat(updatedToUrl.content()).isNull();
        assertThat(updatedToUrl.url()).isEqualTo("https://example.com/v2");

        SubmissionDto updatedToContent = submissionService.submit(
                assignment.getId(), student.getId(), "  نسخه سوم  ", null);
        assertThat(updatedToContent.id()).isEqualTo(first.id());
        assertThat(updatedToContent.content()).isEqualTo("نسخه سوم");
        assertThat(updatedToContent.url()).isNull();

        submissionService.grade(first.id(), instructor.getId(), new GradeRequest(16, "ثبت شد"));

        assertThatThrownBy(() -> submissionService.submit(
                assignment.getId(), student.getId(), "نسخه چهارم", null))
                .isInstanceOf(ConflictException.class);
    }

    // --- SubmissionService.listForAssignment ---

    @Test
    void listForAssignmentReturnsAllForOwnerInstructorAndOnlyOwnForStudent() {
        AppUser owner = fixtures.instructor();
        AppUser otherInstructor = fixtures.instructor();
        AppUser student1 = fixtures.student();
        AppUser student2 = fixtures.student();
        AppUser outsider = fixtures.student();

        Course course = fixtures.publishedCourse(owner);
        fixtures.enroll(course, student1);
        fixtures.enroll(course, student2);
        Assignment assignment = fixtures.publishedAssignment(course);

        fixtures.submission(assignment, student1, "پاسخ ۱", null);
        fixtures.submission(assignment, student2, "پاسخ ۲", null);

        List<SubmissionDto> instructorList = submissionService.listForAssignment(assignment.getId(), owner.getId());
        assertThat(instructorList).hasSize(2);

        assertThatThrownBy(() -> submissionService.listForAssignment(assignment.getId(), otherInstructor.getId()))
                .isInstanceOf(ForbiddenException.class);

        List<SubmissionDto> student1List = submissionService.listForAssignment(assignment.getId(), student1.getId());
        assertThat(student1List)
                .hasSize(1)
                .extracting(SubmissionDto::content)
                .containsExactly("پاسخ ۱");

        assertThatThrownBy(() -> submissionService.listForAssignment(assignment.getId(), outsider.getId()))
                .isInstanceOf(ForbiddenException.class);
    }

    // --- SubmissionService.grade & mySubmissions ---

    @Test
    void gradeValidatesOwnershipExistenceAndBoundaries() {
        AppUser owner = fixtures.instructor();
        AppUser otherInstructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.publishedCourse(owner);
        fixtures.enroll(course, student);
        Assignment assignment = fixtures.publishedAssignment(course);
        Submission submission = fixtures.submission(assignment, student, "پاسخ", null);

        assertThatThrownBy(() -> submissionService.grade(999_999L, owner.getId(), new GradeRequest(10, null)))
                .isInstanceOf(NotFoundException.class);

        assertThatThrownBy(() -> submissionService.grade(
                submission.getId(), student.getId(), new GradeRequest(10, null)))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> submissionService.grade(
                submission.getId(), otherInstructor.getId(), new GradeRequest(10, null)))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> submissionService.grade(
                submission.getId(), owner.getId(), new GradeRequest(null, "بدون نمره")))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> submissionService.grade(
                submission.getId(), owner.getId(), new GradeRequest(-1, "منفی")))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> submissionService.grade(
                submission.getId(), owner.getId(), new GradeRequest(21, "بیش از حد")))
                .isInstanceOf(BadRequestException.class);

        SubmissionDto zero = submissionService.grade(submission.getId(), owner.getId(), new GradeRequest(0, "صفر"));
        assertThat(zero.grade()).isZero();
        assertThat(zero.reviewedAt()).isNotNull();

        SubmissionDto twenty = submissionService.grade(submission.getId(), owner.getId(), new GradeRequest(20, "بیست"));
        assertThat(twenty.grade()).isEqualTo(20);
        assertThat(twenty.letter()).isEqualTo("الف");
    }

    @Test
    void mySubmissionsRejectsInstructor() {
        AppUser instructor = fixtures.instructor();

        assertThatThrownBy(() -> submissionService.mySubmissions(instructor.getId()))
                .isInstanceOf(ForbiddenException.class);
    }

    // --- ReportService.overview ---

    @Test
    void reportHandlesZeroEnrollmentsRoundingAndStudentVisibility() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();

        Course emptyCourse = fixtures.publishedCourse(instructor);
        Assignment emptyAssignment = fixtures.publishedAssignment(emptyCourse);

        Course draft = draftCourse(instructor, "ZZZ999");
        fixtures.publishedAssignment(draft);

        Course threeStudentsCourse = fixtures.publishedCourse(instructor);
        fixtures.enroll(threeStudentsCourse, student);
        fixtures.enroll(threeStudentsCourse, fixtures.student());
        fixtures.enroll(threeStudentsCourse, fixtures.student());
        Assignment oneOfThree = fixtures.publishedAssignment(threeStudentsCourse);
        fixtures.submission(oneOfThree, student, "پاسخ", null);

        List<CourseReportDto> studentReport = reportService.overview(student.getId());
        assertThat(studentReport)
                .extracting(CourseReportDto::courseId)
                .contains(emptyCourse.getId(), threeStudentsCourse.getId())
                .doesNotContain(draft.getId());

        CourseReportDto emptyReport = studentReport.stream()
                .filter(c -> c.courseId().equals(emptyCourse.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(emptyReport.code()).isEqualTo(emptyCourse.getCode());
        assertThat(emptyReport.title()).isEqualTo(emptyCourse.getTitle());
        assertThat(emptyReport.enrollmentCount()).isZero();
        assertThat(emptyReport.assignments())
                .extracting(AssignmentRateDto::assignmentId, AssignmentRateDto::title,
                        AssignmentRateDto::submissionCount, AssignmentRateDto::ratePercent)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                        emptyAssignment.getId(), emptyAssignment.getTitle(), 0L, 0.0));

        CourseReportDto roundedReport = studentReport.stream()
                .filter(c -> c.courseId().equals(threeStudentsCourse.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(roundedReport.assignments())
                .extracting(AssignmentRateDto::ratePercent)
                .containsExactly(33.33);
    }
}
