package ir.ac.sharif.selab.tdd;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.service.EnrollmentService;
import ir.ac.sharif.selab.web.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class EnrollmentClosingRuleTest {

    @Autowired
    private EnrollmentFixtures fixtures;

    @Autowired
    private EnrollmentService enrollmentService;

    @Autowired
    private EnrollmentRepository enrollments;

    @Test
    void enrollmentIsRejectedOnceAnAssignmentIsPublished() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.course(instructor, CourseStatus.PUBLISHED);
        fixtures.assignment(course, AssignmentStatus.PUBLISHED);

        assertThatThrownBy(() -> enrollmentService.enroll(course.getId(), student.getId()))
                .isInstanceOf(BadRequestException.class);
        assertThat(enrollments.existsByCourseIdAndStudentId(course.getId(), student.getId())).isFalse();
    }

    @Test
    void enrollmentSucceedsWhenOnlyDraftAssignmentsExist() {
        AppUser instructor = fixtures.instructor();
        AppUser student = fixtures.student();
        Course course = fixtures.course(instructor, CourseStatus.PUBLISHED);
        fixtures.assignment(course, AssignmentStatus.DRAFT);

        enrollmentService.enroll(course.getId(), student.getId());

        assertThat(enrollments.existsByCourseIdAndStudentId(course.getId(), student.getId())).isTrue();
    }
}
