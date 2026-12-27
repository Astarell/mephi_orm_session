package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.entity.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    @Query("""
            select distinct c from Course c
            left join fetch c.tags
            where (:categoryId is null or c.category.id = :categoryId)
              and (:teacherId is null or c.teacher.id = :teacherId)
              and (:tag = '' or exists (
                    select 1 from c.tags t where lower(t.name) = lower(:tag)
              ))
              and (:search = ''
                   or lower(c.title) like lower(concat('%', :search, '%'))
                   or lower(c.description) like lower(concat('%', :search, '%')))
            order by c.id
            """)
    List<Course> search(@Param("categoryId") Long categoryId,
                        @Param("teacherId") Long teacherId,
                        @Param("tag") String tag,
                        @Param("search") String search);

    @EntityGraph(attributePaths = {"category", "teacher", "tags"})
    @Query("select c from Course c where c.id = :id")
    Optional<Course> findWithDetailsById(@Param("id") Long id);

    @Query("""
            select distinct c from Course c
            left join fetch c.modules
            left join fetch c.category
            left join fetch c.teacher
            where c.id = :id
            """)
    Optional<Course> findWithModulesById(@Param("id") Long id);

    List<Course> findDistinctByTagsId(Long tagId);

    boolean existsByTeacherId(Long teacherId);

    boolean existsByCategoryId(Long categoryId);
}
