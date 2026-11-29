package ir.ac.sharif.selab.service;

import ir.ac.sharif.selab.domain.Announcement;
import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.CourseStatus;
import ir.ac.sharif.selab.domain.Enrollment;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.repository.AnnouncementRepository;
import ir.ac.sharif.selab.repository.EnrollmentRepository;
import ir.ac.sharif.selab.web.BadRequestException;
import ir.ac.sharif.selab.web.ForbiddenException;
import ir.ac.sharif.selab.web.dto.AnnouncementDto;
import ir.ac.sharif.selab.web.dto.CreateAnnouncementRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcements;
    private final EnrollmentRepository enrollments;
    private final CourseService courses;
    private final DemoUserResolver demoUsers;
    private final AudienceStrategy audienceStrategy;

    @Autowired
    public AnnouncementService(AnnouncementRepository announcements,
                               EnrollmentRepository enrollments,
                               CourseService courses,
                               DemoUserResolver demoUsers) {
        this(announcements, enrollments, courses, demoUsers, new EnrolledStudentsAudienceStrategy());
    }

    AnnouncementService(AnnouncementRepository announcements,
                        EnrollmentRepository enrollments,
                        CourseService courses,
                        DemoUserResolver demoUsers,
                        AudienceStrategy audienceStrategy) {
        this.announcements = announcements;
        this.enrollments = enrollments;
        this.courses = courses;
        this.demoUsers = demoUsers;
        this.audienceStrategy = Objects.requireNonNull(audienceStrategy, "audienceStrategy");
    }

    @Transactional(readOnly = true)
    public List<AnnouncementDto> list(Long courseId, Long userId) {
        AppUser user = demoUsers.require(userId);
        Course course = courses.findCourse(courseId);
        if (user.getRole() == Role.INSTRUCTOR) {
            demoUsers.requireOwner(course.getInstructor(), user.getId());
        } else {
            if (course.getStatus() != CourseStatus.PUBLISHED) {
                throw new ForbiddenException("این درس منتشر نشده است");
            }
            if (!enrollments.existsByCourseIdAndStudentId(courseId, user.getId())) {
                throw new ForbiddenException("ابتدا در این درس ثبت‌نام کنید");
            }
        }
        return announcements.findByCourseIdOrderByCreatedAtDesc(courseId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public AnnouncementDto publish(Long courseId, Long instructorId, CreateAnnouncementRequest request) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Course course = courses.findCourse(courseId);
        demoUsers.requireOwner(course.getInstructor(), instructor.getId());
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new BadRequestException("اعلان فقط برای درس منتشرشده ثبت می‌شود");
        }
        if (request.title() == null || request.title().trim().isEmpty()) {
            throw new BadRequestException("عنوان اعلان الزامی است");
        }
        if (request.body() == null || request.body().trim().isEmpty()) {
            throw new BadRequestException("متن اعلان الزامی است");
        }
        AudienceSummary audience = audienceStrategy.resolve(enrollments.findByCourseId(courseId));
        Announcement announcement = new Announcement(
                course,
                request.title().trim(),
                request.body().trim(),
                audience.summary(),
                audience.count());
        return toDto(announcements.save(announcement));
    }

    private AnnouncementDto toDto(Announcement announcement) {
        return new AnnouncementDto(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getBody(),
                announcement.getCreatedAt(),
                announcement.getAudienceCount(),
                announcement.getAudienceSummary());
    }

    /**
     * Resolved target audience count and formatted summary for an announcement.
     */
    record AudienceSummary(int count, String summary) {
    }

    /**
     * Strategy for resolving and summarizing an announcement's audience from course enrollments.
     */
    interface AudienceStrategy {
        AudienceSummary resolve(List<Enrollment> courseEnrollments);
    }

    private static final class EnrolledStudentsAudienceStrategy implements AudienceStrategy {

        private static final String EMPTY_SUMMARY = "هیچ دانشجویی ثبت‌نام نکرده است";
        private static final String PREFIX = "دانشجویان: ";
        private static final String DELIMITER = "، ";

        @Override
        public AudienceSummary resolve(List<Enrollment> courseEnrollments) {
            List<String> names = courseEnrollments.stream()
                    .map(Enrollment::getStudent)
                    .filter(Objects::nonNull)
                    .map(AppUser::getFullName)
                    .filter(Objects::nonNull)
                    .sorted()
                    .toList();
            if (names.isEmpty()) {
                return new AudienceSummary(0, EMPTY_SUMMARY);
            }
            String summary = names.stream().collect(Collectors.joining(DELIMITER, PREFIX, ""));
            return new AudienceSummary(names.size(), summary);
        }
    }
}
