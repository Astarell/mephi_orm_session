package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizSubmissionResponse;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.UpdateQuizRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Quizzes", description = "Тесты: прохождение, результаты и управление вопросами")
@RestController
@RequestMapping("/api/quizzes")
@RequiredArgsConstructor
public class QuizController {

    private final QuizService quizService;

    @Operation(summary = "Получить тест для прохождения (без правильных ответов)")
    @GetMapping("/{id}")
    public QuizResponse get(@PathVariable Long id) {
        return quizService.getQuiz(id);
    }

    @Operation(summary = "Получить тест для редактирования (с правильными ответами)")
    @GetMapping("/{id}/manage")
    public QuizManagementResponse getForManagement(@PathVariable Long id) {
        return quizService.getQuizForManagement(id);
    }

    @Operation(summary = "Обновить параметры теста")
    @PutMapping("/{id}")
    public QuizManagementResponse update(@PathVariable Long id, @Valid @RequestBody UpdateQuizRequest request) {
        return quizService.updateQuiz(id, request);
    }

    @Operation(summary = "Удалить тест (каскадно с вопросами, вариантами и результатами)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        quizService.deleteQuiz(id);
    }

    @Operation(summary = "Добавить вопрос в тест")
    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionManagementResponse addQuestion(@PathVariable Long id,
                                                  @Valid @RequestBody QuestionRequest request) {
        return quizService.addQuestion(id, request);
    }

    @Operation(summary = "Пройти тест студентом; ответы передаются как {questionId: [optionId, ...]}")
    @PostMapping("/{id}/take")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizSubmissionResponse take(@PathVariable Long id,
                                       @RequestParam Long studentId,
                                       @Valid @RequestBody TakeQuizRequest request) {
        return quizService.takeQuiz(id, studentId, request);
    }

    @Operation(summary = "Результаты теста по всем студентам")
    @GetMapping("/{id}/results")
    public List<QuizSubmissionResponse> results(@PathVariable Long id) {
        return quizService.listResultsByQuiz(id);
    }
}
