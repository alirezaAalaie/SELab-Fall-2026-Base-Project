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
import ir.ac.sharif.selab.web.NotFoundException;
import ir.ac.sharif.selab.web.dto.AnnouncementDto;
import ir.ac.sharif.selab.web.dto.CreateAnnouncementRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcements;
    private final EnrollmentRepository enrollments;
    private final CourseService courses;
    private final DemoUserResolver demoUsers;

    @PersistenceContext
    private EntityManager entityManager;

    public AnnouncementService(AnnouncementRepository announcements,
                               EnrollmentRepository enrollments,
                               CourseService courses,
                               DemoUserResolver demoUsers) {
        this.announcements = announcements;
        this.enrollments = enrollments;
        this.courses = courses;
        this.demoUsers = demoUsers;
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
        List<Enrollment> courseEnrollments = enrollments.findByCourseId(courseId);
        List<String> names = new ArrayList<>();
        for (Enrollment enrollment : courseEnrollments) {
            if (enrollment.getStudent() != null && enrollment.getStudent().getFullName() != null) {
                names.add(enrollment.getStudent().getFullName());
            }
        }
        Collections.sort(names);
        StringBuilder summary = new StringBuilder();
        if (names.isEmpty()) {
            summary.append("هیچ دانشجویی ثبت‌نام نکرده است");
        } else {
            summary.append("دانشجویان: ");
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) {
                    summary.append("، ");
                }
                summary.append(names.get(i));
            }
        }
        Announcement announcement = new Announcement(
                course,
                request.title().trim(),
                request.body().trim(),
                summary.toString(),
                names.size());
        Announcement saved = announcements.save(announcement);
        return toDto(saved);
    }

    @Transactional
    public AnnouncementDto update(Long courseId,
                                  Long announcementId,
                                  Long instructorId,
                                  CreateAnnouncementRequest request) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Course course = courses.findCourse(courseId);
        demoUsers.requireOwner(course.getInstructor(), instructor.getId());
        Announcement announcement = findOwnedAnnouncement(courseId, announcementId);
        if (request.title() == null || request.title().trim().isEmpty()) {
            throw new BadRequestException("عنوان اعلان الزامی است");
        }
        if (request.body() == null || request.body().trim().isEmpty()) {
            throw new BadRequestException("متن اعلان الزامی است");
        }
        String trimmedTitle = request.title().trim();
        String trimmedBody = request.body().trim();
        entityManager.createQuery(
                        "update Announcement a set a.title = :title, a.body = :body "
                                + "where a.id = :id and a.course.id = :courseId")
                .setParameter("title", trimmedTitle)
                .setParameter("body", trimmedBody)
                .setParameter("id", announcement.getId())
                .setParameter("courseId", courseId)
                .executeUpdate();
        entityManager.refresh(announcement);
        return toDto(announcement);
    }

    @Transactional
    public void delete(Long courseId, Long announcementId, Long instructorId) {
        AppUser instructor = demoUsers.requireInstructor(instructorId);
        Course course = courses.findCourse(courseId);
        demoUsers.requireOwner(course.getInstructor(), instructor.getId());
        Announcement announcement = findOwnedAnnouncement(courseId, announcementId);
        announcements.delete(announcement);
    }

    private Announcement findOwnedAnnouncement(Long courseId, Long announcementId) {
        Announcement announcement = announcements.findById(announcementId)
                .orElseThrow(() -> new NotFoundException("اعلان یافت نشد"));
        if (!announcement.getCourse().getId().equals(courseId)) {
            throw new NotFoundException("اعلان یافت نشد");
        }
        return announcement;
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
}
