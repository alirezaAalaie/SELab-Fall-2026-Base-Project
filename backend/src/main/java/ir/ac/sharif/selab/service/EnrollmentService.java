package ir.ac.sharif.selab.service;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Enrollment;
import ir.ac.sharif.selab.repository.AssignmentRepository;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.web.BadRequestException;
import ir.ac.sharif.selab.web.ConflictException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseService courses;
    private final DemoUserResolver demoUsers;
    private final AssignmentRepository assignments;

    public EnrollmentService(EnrollmentRepository enrollments,
                             CourseService courses,
                             DemoUserResolver demoUsers,
                             AssignmentRepository assignments) {
        this.enrollments = enrollments;
        this.courses = courses;
        this.demoUsers = demoUsers;
        this.assignments = assignments;
    }

    @Transactional
    public void enroll(Long courseId, Long studentId) {
        AppUser student = demoUsers.requireStudent(studentId);
        Course course = courses.findCourse(courseId);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BadRequestException("ثبت‌نام فقط برای درس‌های منتشرشده ممکن است");
        }
        if (assignments.existsByCourseIdAndStatus(courseId, AssignmentStatus.PUBLISHED)) {
            throw new BadRequestException("پس از انتشار اولین تکلیف، ثبت‌نام در این درس بسته شده است");
        }
        if (enrollments.existsByCourseIdAndStudentId(courseId, student.getId())) {
            throw new ConflictException("شما قبلاً در این درس ثبت‌نام کرده‌اید");
        }
        enrollments.save(new Enrollment(course, student, Instant.now()));
    }
}
