package ir.ac.sharif.selab.coverage;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.domain.Submission;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.repository.SubmissionRepository;
import ir.ac.sharif.selab.service.AssignmentService;
import ir.ac.sharif.selab.service.DemoUserResolver;
import ir.ac.sharif.selab.service.GradeScale;
import ir.ac.sharif.selab.service.SubmissionService;
import ir.ac.sharif.selab.web.dto.SubmissionDto;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubmissionServiceNullDueAtTest {

    @Test
    void submitAllowsAssignmentWithNullDueAt() {
        SubmissionRepository submissions = mock(SubmissionRepository.class);
        EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
        AssignmentService assignments = mock(AssignmentService.class);
        DemoUserResolver demoUsers = mock(DemoUserResolver.class);
        GradeScale gradeScale = new GradeScale();

        SubmissionService service = new SubmissionService(
                submissions, enrollments, assignments, demoUsers, gradeScale);

        AppUser student = mock(AppUser.class);
        when(student.getId()).thenReturn(2L);
        when(student.getFullName()).thenReturn("دانشجو");
        when(demoUsers.requireStudent(2L)).thenReturn(student);

        Course course = mock(Course.class);
        when(course.getId()).thenReturn(10L);
        when(course.getStatus()).thenReturn(CourseStatus.PUBLISHED);

        Assignment assignment = mock(Assignment.class);
        when(assignment.getId()).thenReturn(20L);
        when(assignment.getTitle()).thenReturn("تکلیف");
        when(assignment.getCourse()).thenReturn(course);
        when(assignment.getStatus()).thenReturn(AssignmentStatus.PUBLISHED);
        when(assignment.getDueAt()).thenReturn(null);
        when(assignments.findAssignment(20L)).thenReturn(assignment);

        when(enrollments.existsByCourseIdAndStudentId(10L, 2L)).thenReturn(true);
        when(submissions.findByAssignmentIdAndStudentId(20L, 2L)).thenReturn(Optional.empty());
        when(submissions.save(any(Submission.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmissionDto dto = service.submit(20L, 2L, null, "https://example.com/ok");
        assertThat(dto.url()).isEqualTo("https://example.com/ok");
    }
}
