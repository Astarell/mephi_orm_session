package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
import com.mephi.eduplatform.service.AssignmentService;
import com.mephi.eduplatform.service.SubmissionService;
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

@Tag(name = "Assignments", description = "Домашние задания и отправка решений студентами")
@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
public class AssignmentController {

    private final AssignmentService assignmentService;
    private final SubmissionService submissionService;

    @Operation(summary = "Получить задание по id")
    @GetMapping("/{id}")
    public AssignmentResponse get(@PathVariable Long id) {
        return assignmentService.get(id);
    }

    @Operation(summary = "Список заданий (фильтры lessonId или courseId; без фильтров - все задания)")
    @GetMapping
    public List<AssignmentResponse> list(@RequestParam(required = false) Long lessonId,
                                         @RequestParam(required = false) Long courseId) {
        return assignmentService.list(lessonId, courseId);
    }

    @Operation(summary = "Обновить задание")
    @PutMapping("/{id}")
    public AssignmentResponse update(@PathVariable Long id, @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.update(id, request);
    }

    @Operation(summary = "Удалить задание (каскадно с решениями)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        assignmentService.delete(id);
    }

    @Operation(summary = "Отправить решение задания (один студент - одно решение на задание)")
    @PostMapping("/{assignmentId}/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionResponse submit(@PathVariable Long assignmentId,
                                     @RequestParam Long studentId,
                                     @Valid @RequestBody SubmissionRequest request) {
        return submissionService.submit(assignmentId, studentId, request);
    }

    @Operation(summary = "Все решения по заданию")
    @GetMapping("/{assignmentId}/submissions")
    public List<SubmissionResponse> submissions(@PathVariable Long assignmentId) {
        return submissionService.list(assignmentId, null);
    }
}
