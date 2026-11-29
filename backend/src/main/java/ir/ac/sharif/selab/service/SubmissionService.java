package ir.ac.sharif.selab.service;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.domain.Submission;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.repository.SubmissionRepository;
import ir.ac.sharif.selab.web.BadRequestException;
import ir.ac.sharif.selab.web.ConflictException;
import ir.ac.sharif.selab.web.ForbiddenException;
import ir.ac.sharif.selab.web.NotFoundException;
import ir.ac.sharif.selab.web.dto.GradeRequest;
import ir.ac.sharif.selab.web.dto.SubmissionDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SubmissionService {

    private static final int MAX_CONTENT_LENGTH = 5000;
    private static final int MAX_URL_LENGTH = 2000;
    private static final int MIN_GRADE = 0;
    private static final int MAX_GRADE = 20;

    private final SubmissionRepository submissions;
    private final EnrollmentRepository enrollments;
    private final AssignmentService assignments;
    private final DemoUserResolver demoUsers;
    private final GradeScale gradeScale;

    public SubmissionService(SubmissionRepository submissions,
                             EnrollmentRepository enrollments,
                             AssignmentService assignments,
                             DemoUserResolver demoUsers,
                             GradeScale gradeScale) {
        this.submissions = submissions;
        this.enrollments = enrollments;
        this.assignments = assignments;
        this.demoUsers = demoUsers;
        this.gradeScale = gradeScale;
    }

    @Transactional
    public SubmissionDto submit(Long assignmentId, Long studentId, String content, String url) {
        AppUser student = demoUsers.requireStudent(studentId);
        Assignment assignment = assignments.findAssignment(assignmentId);
        requirePublished(assignment);
        requireEnrolled(assignment.getCourse(), student);
        NormalizedAnswer answer = normalizeAndValidateAnswer(content, url);
        requireBeforeDeadline(assignment);
        return saveOrUpdateSubmission(assignment, student, answer);
    }

    @Transactional(readOnly = true)
    public List<SubmissionDto> listForAssignment(Long assignmentId, Long userId) {
        AppUser user = demoUsers.require(userId);
        Assignment assignment = assignments.findAssignment(assignmentId);
        return findVisibleSubmissions(assignment, user).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public SubmissionDto grade(Long submissionId, Long instructorId, GradeRequest request) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Submission submission = submissions.findById(submissionId)
                .orElseThrow(() -> new NotFoundException("پاسخ یافت نشد"));
        demoUsers.requireOwner(submission.getAssignment().getCourse().getInstructor(), instructor.getId());
        validateGrade(request.grade());
        submission.review(request.grade(), request.feedback(), Instant.now());
        return toDto(submission);
    }

    @Transactional(readOnly = true)
    public List<SubmissionDto> mySubmissions(Long studentId) {
        AppUser student = demoUsers.requireStudent(studentId);
        return submissions.findByStudentIdOrderBySubmittedAtDesc(student.getId()).stream()
                .map(this::toDto)
                .toList();
    }

    private void requirePublished(Assignment assignment) {
        if (assignment.getStatus() != AssignmentStatus.PUBLISHED) {
            throw new BadRequestException("تکلیف منتشر نشده است");
        }
        if (assignment.getCourse().getStatus() != CourseStatus.PUBLISHED) {
            throw new BadRequestException("درس منتشر نشده است");
        }
    }

    private void requireEnrolled(Course course, AppUser user) {
        if (!enrollments.existsByCourseIdAndStudentId(course.getId(), user.getId())) {
            throw new ForbiddenException("ابتدا در این درس ثبت‌نام کنید");
        }
    }

    private void requireBeforeDeadline(Assignment assignment) {
        if (assignment.getDueAt() != null && Instant.now().isAfter(assignment.getDueAt())) {
            throw new BadRequestException("مهلت ارسال این تکلیف گذشته است");
        }
    }

    private NormalizedAnswer normalizeAndValidateAnswer(String rawContent, String rawUrl) {
        String content = trimToNull(rawContent);
        String url = trimToNull(rawUrl);
        if ((content != null) == (url != null)) {
            throw new BadRequestException("پاسخ باید متنی یا یک نشانی اینترنتی باشد");
        }
        if (content != null && content.length() > MAX_CONTENT_LENGTH) {
            throw new BadRequestException("متن پاسخ بیش از حد مجاز است");
        }
        if (url != null) {
            if (!(url.startsWith("http://") || url.startsWith("https://"))) {
                throw new BadRequestException("نشانی اینترنتی باید با http یا https شروع شود");
            }
            if (url.length() > MAX_URL_LENGTH) {
                throw new BadRequestException("نشانی اینترنتی بیش از حد مجاز است");
            }
        }
        return new NormalizedAnswer(content, url);
    }

    private SubmissionDto saveOrUpdateSubmission(Assignment assignment, AppUser student, NormalizedAnswer answer) {
        Submission existing = submissions.findByAssignmentIdAndStudentId(assignment.getId(), student.getId())
                .orElse(null);
        if (existing != null) {
            if (existing.getGrade() != null) {
                throw new ConflictException("پاسخ نمره‌دار قابل ویرایش نیست");
            }
            existing.updateAnswer(answer.content(), answer.url());
            return toDto(existing);
        }
        Submission created = new Submission(assignment, student, answer.content(), answer.url());
        return toDto(submissions.save(created));
    }

    private List<Submission> findVisibleSubmissions(Assignment assignment, AppUser user) {
        if (user.getRole() == Role.INSTRUCTOR) {
            demoUsers.requireOwner(assignment.getCourse().getInstructor(), user.getId());
            return submissions.findByAssignmentIdOrderBySubmittedAtAsc(assignment.getId());
        }
        requireEnrolled(assignment.getCourse(), user);
        return submissions.findByAssignmentIdAndStudentId(assignment.getId(), user.getId())
                .map(List::of)
                .orElseGet(List::of);
    }

    private void validateGrade(Integer grade) {
        if (grade == null || grade < MIN_GRADE || grade > MAX_GRADE) {
            throw new BadRequestException("نمره باید بین ۰ تا ۲۰ باشد");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private SubmissionDto toDto(Submission submission) {
        return new SubmissionDto(
                submission.getId(),
                submission.getAssignment().getId(),
                submission.getAssignment().getTitle(),
                submission.getStudent().getFullName(),
                submission.getContent(),
                submission.getUrl(),
                submission.getSubmittedAt(),
                submission.getGrade(),
                gradeScale.letterFor(submission.getGrade()),
                submission.getFeedback(),
                submission.getReviewedAt());
    }

    private record NormalizedAnswer(String content, String url) {
    }
}
