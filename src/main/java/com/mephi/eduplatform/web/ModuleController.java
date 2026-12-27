package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.LessonResponse;
import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizResponse;
import com.mephi.eduplatform.service.LessonService;
import com.mephi.eduplatform.service.ModuleService;
import com.mephi.eduplatform.service.QuizService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Modules", description = "Модули курса, уроки внутри модуля и тест модуля")
@RestController
@RequestMapping("/api/modules")
@RequiredArgsConstructor
public class ModuleController {

    private final ModuleService moduleService;
    private final LessonService lessonService;
    private final QuizService quizService;

    @Operation(summary = "Получить модуль по id")
    @GetMapping("/{moduleId}")
    public ModuleResponse get(@PathVariable Long moduleId) {
        return moduleService.get(moduleId);
    }

    @Operation(summary = "Обновить модуль")
    @PutMapping("/{moduleId}")
    public ModuleResponse update(@PathVariable Long moduleId, @Valid @RequestBody ModuleRequest request) {
        return moduleService.update(moduleId, request);
    }

    @Operation(summary = "Удалить модуль (каскадно с уроками, заданиями, тестом и прогрессом)")
    @DeleteMapping("/{moduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long moduleId) {
        moduleService.delete(moduleId);
    }

    @Operation(summary = "Добавить урок в модуль")
    @PostMapping("/{moduleId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public LessonResponse addLesson(@PathVariable Long moduleId, @Valid @RequestBody LessonRequest request) {
        return lessonService.addLesson(moduleId, request);
    }

    @Operation(summary = "Список уроков модуля")
    @GetMapping("/{moduleId}/lessons")
    public List<LessonResponse> listLessons(@PathVariable Long moduleId) {
        return lessonService.listByModule(moduleId);
    }

    @Operation(summary = "Создать тест модуля (один тест на модуль, 1:1)")
    @PostMapping("/{moduleId}/quiz")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizManagementResponse createQuiz(@PathVariable Long moduleId, @Valid @RequestBody QuizRequest request) {
        return quizService.createQuiz(moduleId, request);
    }

    @Operation(summary = "Получить тест модуля без правильных ответов")
    @GetMapping("/{moduleId}/quiz")
    public QuizResponse getQuiz(@PathVariable Long moduleId) {
        return quizService.getByModule(moduleId);
    }
}
