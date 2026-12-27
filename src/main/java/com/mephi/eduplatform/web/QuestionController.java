package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Questions", description = "Редактирование и удаление вопросов теста")
@RestController
@RequestMapping("/api/questions")
@RequiredArgsConstructor
public class QuestionController {

    private final QuizService quizService;

    @Operation(summary = "Заменить вопрос и его варианты ответа")
    @PutMapping("/{id}")
    public QuestionManagementResponse update(@PathVariable Long id,
                                             @Valid @RequestBody QuestionRequest request) {
        return quizService.updateQuestion(id, request);
    }

    @Operation(summary = "Удалить вопрос (нельзя удалить единственный вопрос теста)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        quizService.deleteQuestion(id);
    }
}
