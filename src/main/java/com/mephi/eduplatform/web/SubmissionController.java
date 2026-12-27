package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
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

@Tag(name = "Submissions", description = "Решения заданий: редактирование, проверка и оценивание")
@RestController
@RequestMapping("/api/submissions")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;

    @Operation(summary = "Получить решение по id")
    @GetMapping("/{id}")
    public SubmissionResponse get(@PathVariable Long id) {
        return submissionService.get(id);
    }

    @Operation(summary = "Список решений (фильтры assignmentId или studentId; без фильтров - все)")
    @GetMapping
    public List<SubmissionResponse> list(@RequestParam(required = false) Long assignmentId,
                                         @RequestParam(required = false) Long studentId) {
        return submissionService.list(assignmentId, studentId);
    }

    @Operation(summary = "Изменить текст решения до проверки преподавателем")
    @PutMapping("/{id}")
    public SubmissionResponse update(@PathVariable Long id, @Valid @RequestBody SubmissionRequest request) {
        return submissionService.updateContent(id, request);
    }

    @Operation(summary = "Оценить решение преподавателем")
    @PostMapping("/{id}/grade")
    public SubmissionResponse grade(@PathVariable Long id, @Valid @RequestBody GradeRequest request) {
        return submissionService.grade(id, request);
    }

    @Operation(summary = "Удалить решение")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        submissionService.delete(id);
    }
}
