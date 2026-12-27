package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseSummaryResponse;
import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.LessonResponse;
import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleResponse;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.AssignmentRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class CourseManagementIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CourseService courseService;
    @Autowired
    private ModuleService moduleService;
    @Autowired
    private LessonService lessonService;
    @Autowired
    private AssignmentService assignmentService;
    @Autowired
    private AssignmentRepository assignmentRepository;

    @Test
    void fullCourseStructureIsStoredAndReturnedById() {
        Fixture fixture = data.createCourseFixture();

        CourseResponse course = courseService.get(fixture.course().id());

        assertThat(course.title()).isEqualTo(fixture.course().title());
        assertThat(course.categoryName()).isEqualTo(fixture.category().name());
        assertThat(course.teacherName()).isEqualTo(fixture.teacher().name());
        assertThat(course.tags()).contains("Java", "tag-" + fixture.course().title().replace("Course ", ""));
        assertThat(course.modules()).hasSize(2);
        assertThat(course.modules().getFirst().orderIndex()).isLessThan(course.modules().get(1).orderIndex());
        assertThat(course.modules().getFirst().lessons()).hasSize(2);
        assertThat(course.modules().get(1).lessons()).hasSize(1);
        assertThat(course.modules().getFirst().lessons().get(1).assignments())
                .extracting("id")
                .containsExactly(fixture.assignment().id());
        assertThat(course.modules().getFirst().quiz()).isNotNull();
        assertThat(course.modules().getFirst().quiz().id()).isEqualTo(fixture.quiz().id());
        assertThat(course.modules().getFirst().quiz().questionsCount()).isEqualTo(2);
        assertThat(course.modules().get(1).quiz()).isNull();

        assertThat(moduleService.listByCourse(fixture.course().id())).hasSize(2);
        assertThat(lessonService.listByModule(fixture.module1().id())).hasSize(2);
        assertThat(assignmentService.list(fixture.lesson2().id(), null)).hasSize(1);
    }

    @Test
    void courseListSupportsCategoryTeacherTagAndSearchFilters() {
        Fixture fixture = data.createCourseFixture();
        String uniqueTitle = fixture.course().title();
        String uniqueTag = "tag-" + uniqueTitle.replace("Course ", "");
        String uniqueTeacher = fixture.teacher().name();

        List<CourseSummaryResponse> byCategory = courseService.list(fixture.category().id(), null, null, null);
        assertThat(byCategory).extracting(CourseSummaryResponse::id).contains(fixture.course().id());

        assertThat(courseService.list(null, fixture.teacher().id(), null, null))
                .allMatch(course -> course.teacherName().equals(uniqueTeacher))
                .extracting(CourseSummaryResponse::id)
                .contains(fixture.course().id());

        assertThat(courseService.list(null, null, uniqueTag.toUpperCase(), null))
                .extracting(CourseSummaryResponse::id)
                .contains(fixture.course().id());

        assertThat(courseService.list(null, null, null, uniqueTitle.toLowerCase()))
                .extracting(CourseSummaryResponse::id)
                .contains(fixture.course().id());

        assertThat(courseService.list(fixture.category().id(), fixture.teacher().id(), uniqueTag, uniqueTitle))
                .extracting(CourseSummaryResponse::id)
                .containsExactly(fixture.course().id());

        assertThat(courseService.list(null, null, "definitely-no-such-tag-xyz", null)).isEmpty();
    }

    @Test
    void moduleAndLessonOrderIndexesAreAutoIncrementedAndDuplicatesRejected() {
        Fixture fixture = data.createCourseFixture();

        ModuleResponse thirdModule = moduleService.addModule(fixture.course().id(), new ModuleRequest(
                "Module 3", "Auto order", null));
        assertThat(thirdModule.orderIndex()).isEqualTo(3);

        ModuleResponse moduleTen = moduleService.addModule(fixture.course().id(), new ModuleRequest(
                "Module 10", "Explicit order", 10));
        assertThat(moduleTen.orderIndex()).isEqualTo(10);

        assertThatThrownBy(() -> moduleService.addModule(fixture.course().id(), new ModuleRequest(
                "Duplicate order module", null, 10)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("порядковым номером 10");

        assertThat(moduleService.update(fixture.module2().id(), new ModuleRequest(
                "Module 2 renamed", "Updated", 2)).title()).isEqualTo("Module 2 renamed");
        assertThatThrownBy(() -> moduleService.update(fixture.module2().id(), new ModuleRequest(
                "Module 2", "Conflicting order", 1)))
                .isInstanceOf(ConflictException.class);

        ModuleResponse secondModule = moduleService.get(fixture.module2().id());
        assertThat(secondModule.lessonCount()).isEqualTo(1);
        LessonResponse thirdLesson = lessonService.addLesson(fixture.module2().id(), new LessonRequest(
                "Lesson 2 of module 2", "Auto order lesson", null, null));
        assertThat(thirdLesson.orderIndex()).isEqualTo(2);

        assertThatThrownBy(() -> lessonService.addLesson(fixture.module2().id(), new LessonRequest(
                "Duplicate lesson", "Duplicate order", null, 1)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("порядковым номером 1");
        assertThatThrownBy(() -> lessonService.update(fixture.lesson1().id(), new LessonRequest(
                "Lesson 1", "Content", null, 2)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void courseCreationChecksTeacherRoleAndReferencedEntities() {
        Fixture fixture = data.createCourseFixture();

        CourseRequest studentAsTeacher = new CourseRequest(
                "Invalid course", "Description", fixture.category().id(), fixture.student().id(),
                10, LocalDate.now().plusDays(1), true, Set.of("Java"));
        assertThatThrownBy(() -> courseService.create(studentAsTeacher))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не является преподавателем");

        CourseRequest missingCategory = new CourseRequest(
                "Invalid course", "Description", 999_999L, fixture.teacher().id(),
                10, LocalDate.now().plusDays(1), true, Set.of("Java"));
        assertThatThrownBy(() -> courseService.create(missingCategory))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Категория");

        CourseRequest missingTeacher = new CourseRequest(
                "Invalid course", "Description", fixture.category().id(), 888_888L,
                10, LocalDate.now().plusDays(1), true, Set.of("Java"));
        assertThatThrownBy(() -> courseService.create(missingTeacher))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Пользователь");
    }

    @Test
    void moduleAndLessonUpdatesAndCascadeDeletionWork() {
        Fixture fixture = data.createCourseFixture();

        ModuleResponse updatedModule = moduleService.update(fixture.module1().id(), new ModuleRequest(
                "Updated module title", "Updated module description", 4));
        assertThat(updatedModule.title()).isEqualTo("Updated module title");
        assertThat(updatedModule.orderIndex()).isEqualTo(4);

        LessonResponse updatedLesson = lessonService.update(fixture.lesson1().id(), new LessonRequest(
                "Updated lesson title", "Updated lesson content", "https://example.com/new-video", 5));
        assertThat(updatedLesson.title()).isEqualTo("Updated lesson title");
        assertThat(updatedLesson.videoUrl()).isEqualTo("https://example.com/new-video");
        assertThat(updatedLesson.orderIndex()).isEqualTo(5);

        AssignmentResponse secondAssignment = assignmentService.create(fixture.lesson1().id(), new AssignmentRequest(
                "Second homework", "More practice", Instant.now().plus(3, ChronoUnit.DAYS), 30));
        assertThat(secondAssignment.submissionsCount()).isZero();

        lessonService.delete(fixture.lesson2().id());
        assertThat(assignmentRepository.existsById(fixture.assignment().id())).isFalse();
        assertThat(lessonService.listByModule(fixture.module1().id())).hasSize(1);

        moduleService.delete(fixture.module2().id());
        assertThatThrownBy(() -> moduleService.get(fixture.module2().id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(moduleService.listByCourse(fixture.course().id())).hasSize(1);
    }
}
