package ir.ac.sharif.selab.web;

import ir.ac.sharif.selab.service.AnnouncementService;
import ir.ac.sharif.selab.service.CourseService;
import ir.ac.sharif.selab.service.EnrollmentService;
import ir.ac.sharif.selab.web.dto.AnnouncementDto;
import ir.ac.sharif.selab.web.dto.CourseDto;
import ir.ac.sharif.selab.web.dto.CreateAnnouncementRequest;
import ir.ac.sharif.selab.web.dto.CreateCourseRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CourseController {

    private final CourseService courses;
    private final EnrollmentService enrollments;
    private final AnnouncementService announcements;

    public CourseController(CourseService courses,
                            EnrollmentService enrollments,
                            AnnouncementService announcements) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.announcements = announcements;
    }

    @GetMapping("/courses")
    public List<CourseDto> list(@RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return courses.list(userId);
    }

    @GetMapping("/courses/{courseId}")
    public CourseDto get(@PathVariable Long courseId,
                         @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return courses.get(courseId, userId);
    }

    @PostMapping("/courses")
    public CourseDto create(@Valid @RequestBody CreateCourseRequest request,
                            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return courses.create(userId, request);
    }

    @PostMapping("/courses/{courseId}/publish")
    public CourseDto publish(@PathVariable Long courseId,
                             @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return courses.publish(courseId, userId);
    }

    @PostMapping("/courses/{courseId}/enrollments")
    public CourseDto enroll(@PathVariable Long courseId,
                            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        enrollments.enroll(courseId, userId);
        return courses.get(courseId, userId);
    }

    @GetMapping("/courses/{courseId}/announcements")
    public List<AnnouncementDto> listAnnouncements(
            @PathVariable Long courseId,
            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return announcements.list(courseId, userId);
    }

    @PostMapping("/courses/{courseId}/announcements")
    public AnnouncementDto publishAnnouncement(
            @PathVariable Long courseId,
            @Valid @RequestBody CreateAnnouncementRequest request,
            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return announcements.publish(courseId, userId, request);
    }

    @PatchMapping("/courses/{courseId}/announcements/{announcementId}")
    public AnnouncementDto updateAnnouncement(
            @PathVariable Long courseId,
            @PathVariable Long announcementId,
            @Valid @RequestBody CreateAnnouncementRequest request,
            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        return announcements.update(courseId, announcementId, userId, request);
    }

    @DeleteMapping("/courses/{courseId}/announcements/{announcementId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAnnouncement(
            @PathVariable Long courseId,
            @PathVariable Long announcementId,
            @RequestHeader(name = "X-Demo-User-Id", required = false) Long userId) {
        announcements.delete(courseId, announcementId, userId);
    }
}
