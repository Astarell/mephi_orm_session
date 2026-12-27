package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByLessonIdOrderByDueDateAsc(Long lessonId);

    List<Assignment> findByLessonModuleCourseIdOrderByDueDateAsc(Long courseId);

    List<Assignment> findAllByOrderByDueDateAsc();
}
