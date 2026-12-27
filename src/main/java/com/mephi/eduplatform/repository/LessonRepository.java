package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

    List<Lesson> findByModuleIdOrderByOrderIndexAsc(Long moduleId);

    Optional<Lesson> findTopByModuleIdOrderByOrderIndexDesc(Long moduleId);

    boolean existsByModuleIdAndOrderIndex(Long moduleId, int orderIndex);
}
