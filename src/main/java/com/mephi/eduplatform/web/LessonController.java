package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.LessonResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.LessonProgressResponse;
import com.mephi.eduplatform.service.AssignmentService;
import com.mephi.eduplatform.service.LessonProgressService;
import com.mephi.eduplatform.service.LessonService;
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

@Tag(name = "Lessons", description = "Уроки, задания урока и отметка о прохождении урока")
@RestController
@RequestMapping("/api/lessons")
@RequiredArgsConstructor
public class LessonController {

    private final LessonService lessonService;
    private final AssignmentService assignmentService;
    private final LessonProgressService lessonProgressService;

    @Operation(summary = "Получить урок по id")
    @GetMapping("/{lessonId}")
    public LessonResponse get(@PathVariable Long lessonId) {
        return lessonService.get(lessonId);
    }

    @Operation(summary = "Обновить урок")
    @PutMapping("/{lessonId}")
    public LessonResponse update(@PathVariable Long lessonId, @Valid @RequestBody LessonRequest request) {
        return lessonService.update(lessonId, request);
    }

    @Operation(summary = "Удалить урок (каскадно с заданиями, решениями и прогрессом)")
    @DeleteMapping("/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long lessonId) {
        lessonService.delete(lessonId);
    }

    @Operation(summary = "Создать задание для урока")
    @PostMapping("/{lessonId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse addAssignment(@PathVariable Long lessonId,
                                            @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.create(lessonId, request);
    }

    @Operation(summary = "Список заданий урока")
    @GetMapping("/{lessonId}/assignments")
    public List<AssignmentResponse> listAssignments(@PathVariable Long lessonId) {
        return assignmentService.list(lessonId, null);
    }

    @Operation(summary = "Отметить урок пройденным (идемпотентно, только для записанного студента)")
    @PostMapping("/{lessonId}/complete")
    public LessonProgressResponse complete(@PathVariable Long lessonId, @RequestParam Long studentId) {
        return lessonProgressService.completeLesson(lessonId, studentId);
    }
}
