package ir.ac.sharif.selab.service;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.repository.AssignmentRepository;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.repository.SubmissionRepository;
import ir.ac.sharif.selab.web.BadRequestException;
import ir.ac.sharif.selab.web.ConflictException;
import ir.ac.sharif.selab.web.ForbiddenException;
import ir.ac.sharif.selab.web.NotFoundException;
import ir.ac.sharif.selab.web.dto.AssignmentDto;
import ir.ac.sharif.selab.web.dto.CreateAssignmentRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AssignmentService {

    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final EnrollmentRepository enrollments;
    private final CourseService courses;
    private final DemoUserResolver demoUsers;

    public AssignmentService(AssignmentRepository assignments,
                             SubmissionRepository submissions,
                             EnrollmentRepository enrollments,
                             CourseService courses,
                             DemoUserResolver demoUsers) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.enrollments = enrollments;
        this.courses = courses;
        this.demoUsers = demoUsers;
    }

    @Transactional(readOnly = true)
    public List<AssignmentDto> listForCourse(Long courseId, Long userId) {
        AppUser user = demoUsers.require(userId);
        Course course = courses.findCourse(courseId);
        if (user.getRole() == Role.INSTRUCTOR) {
            demoUsers.requireOwner(course.getInstructor(), user.getId());
            return assignments.findByCourseIdOrderByDueAtAsc(courseId).stream()
                    .map(assignment -> toDto(assignment, user))
                    .toList();
        }
        if (course.getStatus() != CourseStatus.PUBLISHED || !isEnrolled(course, user)) {
            return List.of();
        }
        return assignments.findByCourseIdOrderByDueAtAsc(courseId).stream()
                .filter(assignment -> assignment.getStatus() == AssignmentStatus.PUBLISHED)
                .map(assignment -> toDto(assignment, user))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssignmentDto get(Long assignmentId, Long userId) {
        AppUser user = demoUsers.require(userId);
        Assignment assignment = findAssignment(assignmentId);
        requireAccess(assignment, user);
        return toDto(assignment, user);
    }

    @Transactional
    public AssignmentDto create(Long courseId, Long instructorId, CreateAssignmentRequest request) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Course course = courses.findCourse(courseId);
        demoUsers.requireOwner(course.getInstructor(), instructor.getId());
        Assignment assignment = assignments.save(new Assignment(
                course,
                request.title().trim(),
                trimOrNull(request.description()),
                request.dueAt()));
        return toDto(assignment, instructor);
    }

    @Transactional
    public AssignmentDto publish(Long assignmentId, Long instructorId) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Assignment assignment = findAssignment(assignmentId);
        demoUsers.requireOwner(assignment.getCourse().getInstructor(), instructor.getId());
        validatePublishable(assignment);
        assignment.publish();
        return toDto(assignment, instructor);
    }

    @Transactional(readOnly = true)
    public Assignment findAssignment(Long assignmentId) {
        return assignments.findById(assignmentId)
                .orElseThrow(() -> new NotFoundException("تکلیف یافت نشد"));
    }

    private void requireAccess(Assignment assignment, AppUser user) {
        Course course = assignment.getCourse();
        if (user.getRole() == Role.INSTRUCTOR) {
            if (!course.getInstructor().getId().equals(user.getId())) {
                throw new ForbiddenException("شما به این تکلیف دسترسی ندارید");
            }
            return;
        }
        if (!isPublishedForStudents(course, assignment)) {
            throw new NotFoundException("تکلیف یافت نشد");
        }
        if (!isEnrolled(course, user)) {
            throw new ForbiddenException("ابتدا در این درس ثبت‌نام کنید");
        }
    }

    private void validatePublishable(Assignment assignment) {
        if (assignment.getCourse().getStatus() != CourseStatus.PUBLISHED) {
            throw new BadRequestException("ابتدا درس را منتشر کنید");
        }
        if (assignment.getStatus() == AssignmentStatus.PUBLISHED) {
            throw new ConflictException("تکلیف قبلاً منتشر شده است");
        }
    }

    private boolean isPublishedForStudents(Course course, Assignment assignment) {
        return course.getStatus() == CourseStatus.PUBLISHED
                && assignment.getStatus() == AssignmentStatus.PUBLISHED;
    }

    private boolean isEnrolled(Course course, AppUser user) {
        return user.getRole() == Role.STUDENT
                && enrollments.existsByCourseIdAndStudentId(course.getId(), user.getId());
    }

    private static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }

    private AssignmentDto toDto(Assignment assignment, AppUser user) {
        boolean submitted = user.getRole() == Role.STUDENT
                && submissions.existsByAssignmentIdAndStudentId(assignment.getId(), user.getId());
        return new AssignmentDto(
                assignment.getId(),
                assignment.getCourse().getId(),
                assignment.getCourse().getTitle(),
                assignment.getTitle(),
                assignment.getDescription(),
                assignment.getDueAt(),
                assignment.getStatus(),
                submitted,
                submissions.countByAssignmentId(assignment.getId()));
    }
}
