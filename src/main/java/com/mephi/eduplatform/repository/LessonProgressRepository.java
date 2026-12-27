package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

    Optional<LessonProgress> findByStudentIdAndLessonId(Long studentId, Long lessonId);

    List<LessonProgress> findByStudentIdOrderByIdAsc(Long studentId);

    List<LessonProgress> findByStudentIdAndLessonModuleCourseIdOrderByIdAsc(Long studentId, Long courseId);
}
