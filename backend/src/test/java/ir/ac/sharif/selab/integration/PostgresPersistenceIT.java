package ir.ac.sharif.selab.integration;

import ir.ac.sharif.selab.domain.AppUser;
import ir.ac.sharif.selab.domain.Course;
import ir.ac.sharif.selab.domain.Role;
import ir.ac.sharif.selab.repository.AnnouncementRepository;
import ir.ac.sharif.selab.repository.AppUserRepository;
import ir.ac.sharif.selab.repository.CourseRepository;
import ir.ac.sharif.selab.service.AnnouncementService;
import ir.ac.sharif.selab.web.dto.AnnouncementDto;
import ir.ac.sharif.selab.web.dto.CreateAnnouncementRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

@SpringBootTest
class PostgresPersistenceIT {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private CourseRepository courses;

    @Autowired
    private AnnouncementRepository announcements;

    @Autowired
    private AnnouncementService announcementService;

    @Test
    void persistsReadsUpdatesAndDeletesAgainstPostgres() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            assertThat(meta.getDatabaseProductName()).isEqualTo("PostgreSQL");
        }

        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        AppUser instructor = null;
        Course course = null;
        Long announcementId = null;

        try {
            instructor = users.saveAndFlush(new AppUser("IT Instructor " + token, Role.INSTRUCTOR));

            Course draft = new Course("IT" + token, "Integration Test Course " + token, instructor);
            draft.publish();
            course = courses.saveAndFlush(draft);

            Course reloadedCourse = courses.findById(course.getId()).orElseThrow();
            assertThat(reloadedCourse.getCode()).isEqualTo("IT" + token);
            assertThat(reloadedCourse.getTitle()).isEqualTo("Integration Test Course " + token);

            AnnouncementDto created = announcementService.publish(
                    course.getId(),
                    instructor.getId(),
                    new CreateAnnouncementRequest("Initial title " + token, "Initial body " + token));
            announcementId = created.id();
            assertThat(announcementId).isNotNull();

            List<AnnouncementDto> afterCreate = announcementService.list(course.getId(), instructor.getId());
            assertThat(afterCreate)
                    .extracting(AnnouncementDto::id, AnnouncementDto::title, AnnouncementDto::body)
                    .containsExactly(tuple(announcementId, "Initial title " + token, "Initial body " + token));
            Instant persistedCreatedAt = afterCreate.get(0).createdAt();

            AnnouncementDto updated = announcementService.update(
                    course.getId(),
                    announcementId,
                    instructor.getId(),
                    new CreateAnnouncementRequest("Updated title " + token, "Updated body " + token));
            assertThat(updated.id()).isEqualTo(announcementId);
            assertThat(updated.createdAt()).isEqualTo(persistedCreatedAt);
            assertThat(updated.title()).isEqualTo("Updated title " + token);
            assertThat(updated.body()).isEqualTo("Updated body " + token);

            List<AnnouncementDto> afterUpdate = announcementService.list(course.getId(), instructor.getId());
            assertThat(afterUpdate)
                    .extracting(AnnouncementDto::id, AnnouncementDto::title, AnnouncementDto::body)
                    .containsExactly(tuple(announcementId, "Updated title " + token, "Updated body " + token));

            announcementService.delete(course.getId(), announcementId, instructor.getId());
            announcementId = null;

            assertThat(announcementService.list(course.getId(), instructor.getId())).isEmpty();
        } finally {
            if (announcementId != null) {
                announcements.deleteById(announcementId);
            }
            if (course != null && course.getId() != null) {
                courses.deleteById(course.getId());
            }
            if (instructor != null && instructor.getId() != null) {
                users.deleteById(instructor.getId());
            }
        }
    }
}
