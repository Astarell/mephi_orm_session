package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseSummaryResponse;
import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewResponse;
import com.mephi.eduplatform.service.CourseService;
import com.mephi.eduplatform.service.EnrollmentService;
import com.mephi.eduplatform.service.ModuleService;
import com.mephi.eduplatform.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Courses", description = "Курсы, их структура, запись студентов и отзывы")
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;
    private final ModuleService moduleService;
    private final EnrollmentService enrollmentService;
    private final ReviewService reviewService;

    @Operation(summary = "Создать курс (категория, преподаватель, теги)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(@Valid @RequestBody CourseRequest request) {
        return courseService.create(request);
    }

    @Operation(summary = "Список курсов с фильтрами categoryId, teacherId, tag, search")
    @GetMapping
    public List<CourseSummaryResponse> list(@RequestParam(required = false) Long categoryId,
                                            @RequestParam(required = false) Long teacherId,
                                            @RequestParam(required = false) String tag,
                                            @RequestParam(required = false) String search) {
        return courseService.list(categoryId, teacherId, tag, search);
    }

    @Operation(summary = "Получить курс с полной структурой: модули, уроки, задания, тест")
    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable Long id) {
        return courseService.get(id);
    }

    @Operation(summary = "Обновить курс")
    @PutMapping("/{id}")
    public CourseResponse update(@PathVariable Long id, @Valid @RequestBody CourseRequest request) {
        return courseService.update(id, request);
    }

    @Operation(summary = "Удалить курс вместе со всей его структурой и учебными данными (каскадно)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        courseService.delete(id);
    }

    @Operation(summary = "Добавить модуль в курс")
    @PostMapping("/{courseId}/modules")
    @ResponseStatus(HttpStatus.CREATED)
    public ModuleResponse addModule(@PathVariable Long courseId, @Valid @RequestBody ModuleRequest request) {
        return moduleService.addModule(courseId, request);
    }

    @Operation(summary = "Список модулей курса")
    @GetMapping("/{courseId}/modules")
    public List<ModuleResponse> listModules(@PathVariable Long courseId) {
        return moduleService.listByCourse(courseId);
    }

    @Operation(summary = "Записать студента на курс")
    @PostMapping("/{courseId}/enroll")
    @ResponseStatus(HttpStatus.CREATED)
    public EnrollmentResponse enroll(@PathVariable Long courseId, @RequestParam Long studentId) {
        return enrollmentService.enroll(courseId, studentId);
    }

    @Operation(summary = "Список студентов, записанных на курс")
    @GetMapping("/{courseId}/enrollments")
    public List<EnrollmentResponse> listEnrollments(@PathVariable Long courseId) {
        return enrollmentService.listByCourse(courseId);
    }

    @Operation(summary = "Оставить отзыв о курсе (только записанный студент)")
    @PostMapping("/{courseId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse addReview(@PathVariable Long courseId,
                                    @RequestParam Long studentId,
                                    @Valid @RequestBody ReviewRequest request) {
        return reviewService.addReview(courseId, studentId, request);
    }

    @Operation(summary = "Отзывы о курсе")
    @GetMapping("/{courseId}/reviews")
    public List<ReviewResponse> listReviews(@PathVariable Long courseId) {
        return reviewService.listByCourse(courseId);
    }
}
