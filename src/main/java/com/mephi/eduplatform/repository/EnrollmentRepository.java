package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findByStudentIdAndCourseId(Long studentId, Long courseId);

    boolean existsByStudentIdAndCourseId(Long studentId, Long courseId);

    List<Enrollment> findByCourseIdOrderByEnrolledAtAsc(Long courseId);

    List<Enrollment> findByStudentIdOrderByEnrolledAtDesc(Long studentId);
}
