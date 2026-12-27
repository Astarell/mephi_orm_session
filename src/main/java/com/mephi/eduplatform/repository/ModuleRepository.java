package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Module;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ModuleRepository extends JpaRepository<Module, Long> {

    List<Module> findByCourseIdOrderByOrderIndexAsc(Long courseId);

    Optional<Module> findTopByCourseIdOrderByOrderIndexDesc(Long courseId);

    boolean existsByCourseIdAndOrderIndex(Long courseId, int orderIndex);

    @Query("select distinct m from Module m left join fetch m.lessons where m.course.id = :courseId order by m.orderIndex")
    List<Module> findWithLessonsByCourseId(@Param("courseId") Long courseId);
}
