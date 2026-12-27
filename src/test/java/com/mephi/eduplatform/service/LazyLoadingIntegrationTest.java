package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.ModuleRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LazyLoadingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private ModuleRepository moduleRepository;

    @Autowired
    private CourseService courseService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void lazyCollectionThrowsOutsideSessionAndFetchStrategiesSolveIt() {
        Fixture fixture = data.createCourseFixture();
        Long courseId = fixture.course().id();

        try {
            Course detached = courseRepository.findById(courseId).orElseThrow();
            assertThat(detached.getTitle()).isEqualTo(fixture.course().title());
            assertThatThrownBy(() -> detached.getModules().size())
                    .isInstanceOf(LazyInitializationException.class)
                    .hasMessageContaining("no Session");
            assertThatThrownBy(() -> detached.getTeacher().getName())
                    .isInstanceOf(LazyInitializationException.class);

            TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
            Integer modulesInsideTransaction = transactionTemplate.execute(status -> {
                Course managed = courseRepository.findById(courseId).orElseThrow();
                int count = managed.getModules().size();

                for (Module module : managed.getModules()) {
                    module.getLessons().size();
                }
                return count;
            });
            assertThat(modulesInsideTransaction).isEqualTo(2);

            Course withGraph = transactionTemplate.execute(status -> {
                Course course = courseRepository.findWithModulesById(courseId).orElseThrow();
                moduleRepository.findWithLessonsByCourseId(courseId);

                course.getTags().size();
                return course;
            });
            assertThat(withGraph).isNotNull();

            assertThat(withGraph.getTeacher().getName()).isEqualTo(fixture.teacher().name());
            assertThat(withGraph.getCategory().getName()).isEqualTo(fixture.category().name());
            assertThat(withGraph.getTags()).extracting("name").contains("Java");
            assertThat(withGraph.getModules()).hasSize(2);
            assertThat(withGraph.getModules().getFirst().getLessons())
                    .extracting("title")
                    .containsExactly(fixture.lesson1().title(), fixture.lesson2().title());
            assertThat(withGraph.getModules().get(1).getLessons()).hasSize(1);

            assertThatThrownBy(() -> withGraph.getEnrollments().size())
                    .isInstanceOf(LazyInitializationException.class);

            Course withEntityGraph = courseRepository.findWithDetailsById(courseId).orElseThrow();
            assertThat(withEntityGraph.getTags()).extracting("name").contains("Java");
            assertThatThrownBy(() -> withEntityGraph.getModules().size())
                    .isInstanceOf(LazyInitializationException.class);

            CourseResponse dto = courseService.get(courseId);
            assertThat(dto.modules()).hasSize(2);
            assertThat(dto.modules().getFirst().lessons()).hasSize(2);
            assertThat(dto.modules().getFirst().lessons().get(1).assignments())
                    .extracting("id")
                    .containsExactly(fixture.assignment().id());
            assertThat(dto.modules().getFirst().quiz().id()).isEqualTo(fixture.quiz().id());
        } finally {
            data.cleanup(fixture);
        }
    }
}
