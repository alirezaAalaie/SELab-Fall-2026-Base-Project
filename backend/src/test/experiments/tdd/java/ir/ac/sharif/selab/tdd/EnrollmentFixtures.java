package ir.ac.sharif.selab.tdd;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Enrollment;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.repository.AppUserRepository;
import ir.ac.sharif.selab.repository.AssignmentRepository;
import ir.ac.sharif.selab.repository.CourseRepository;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class EnrollmentFixtures {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private final AppUserRepository users;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final AssignmentRepository assignments;

    public EnrollmentFixtures(AppUserRepository users,
                              CourseRepository courses,
                              EnrollmentRepository enrollments,
                              AssignmentRepository assignments) {
        this.users = users;
        this.courses = courses;
        this.enrollments = enrollments;
        this.assignments = assignments;
    }

    public AppUser student() {
        return users.save(new AppUser("دانشجوی تمرین " + SEQUENCE.incrementAndGet(), Role.STUDENT));
    }

    public AppUser instructor() {
        return users.save(new AppUser("استاد تمرین " + SEQUENCE.incrementAndGet(), Role.INSTRUCTOR));
    }

    public Course course(AppUser instructor, CourseStatus status) {
        Course course = new Course(
                "TDD" + SEQUENCE.incrementAndGet(),
                "درس تمرین " + SEQUENCE.get(),
                instructor);
        if (status == CourseStatus.PUBLISHED) {
            course.publish();
        }
        return courses.save(course);
    }

    public void enroll(Course course, AppUser student) {
        enrollments.save(new Enrollment(course, student, Instant.now()));
    }

    public Assignment assignment(Course course, AssignmentStatus status) {
        Assignment assignment = new Assignment(
                course,
                "تکلیف تمرین " + SEQUENCE.incrementAndGet(),
                "توضیحات تکلیف",
                Instant.now().plus(7, ChronoUnit.DAYS));
        if (status == AssignmentStatus.PUBLISHED) {
            assignment.publish();
        }
        return assignments.save(assignment);
    }
}
