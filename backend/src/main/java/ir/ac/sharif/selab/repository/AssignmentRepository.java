package ir.ac.sharif.selab.repository;

import ir.ac.sharif.selab.domain.Assignment;
import ir.ac.sharif.selab.domain.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByCourseIdOrderByDueAtAsc(Long courseId);

    long countByCourseId(Long courseId);

    boolean existsByCourseIdAndStatus(Long courseId, AssignmentStatus status);
}
