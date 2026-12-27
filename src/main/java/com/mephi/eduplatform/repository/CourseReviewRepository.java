package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.CourseReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    List<CourseReview> findByCourseIdOrderByCreatedAtDesc(Long courseId);

    List<CourseReview> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);
}
