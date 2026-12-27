package com.mephi.eduplatform.service;

import com.mephi.eduplatform.entity.AnswerOption;
import com.mephi.eduplatform.entity.Question;
import com.mephi.eduplatform.entity.Quiz;
import com.mephi.eduplatform.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class QuizEvaluator {

    public Evaluation evaluate(Quiz quiz, Map<Long, List<Long>> answers) {
        if (quiz.getQuestions() == null || quiz.getQuestions().isEmpty()) {
            throw new BadRequestException("В тесте #" + quiz.getId() + " нет вопросов");
        }
        Map<Long, List<Long>> safeAnswers = answers == null ? Map.of() : answers;

        Set<Long> questionIds = quiz.getQuestions().stream()
                .map(Question::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (Long answeredQuestionId : safeAnswers.keySet()) {
            if (answeredQuestionId == null || !questionIds.contains(answeredQuestionId)) {
                throw new BadRequestException("Вопрос #" + answeredQuestionId + " не относится к тесту #"
                        + quiz.getId());
            }
        }

        int score = 0;
        int maxScore = 0;
        for (Question question : quiz.getQuestions()) {
            if (question.getPoints() <= 0) {
                throw new BadRequestException("Вопрос #" + question.getId() + " имеет некорректное количество баллов");
            }
            maxScore += question.getPoints();

            List<Long> rawSelected = safeAnswers.get(question.getId());
            Set<Long> selected = new HashSet<>();
            if (rawSelected != null) {
                for (Long optionId : rawSelected) {
                    if (optionId == null) {
                        throw new BadRequestException("Вариант ответа для вопроса #" + question.getId() + " не указан");
                    }
                    selected.add(optionId);
                }
            }

            Set<Long> availableOptionIds = question.getOptions().stream()
                    .map(AnswerOption::getId)
                    .collect(Collectors.toSet());
            for (Long selectedOptionId : selected) {
                if (!availableOptionIds.contains(selectedOptionId)) {
                    throw new BadRequestException("Вариант #" + selectedOptionId
                            + " не относится к вопросу #" + question.getId());
                }
            }

            Set<Long> correctOptionIds = question.getOptions().stream()
                    .filter(AnswerOption::isCorrect)
                    .map(AnswerOption::getId)
                    .collect(Collectors.toSet());

            if (!selected.isEmpty() && selected.equals(correctOptionIds)) {
                score += question.getPoints();
            }
        }

        double percentage = maxScore == 0 ? 0.0 : round2(score * 100.0 / maxScore);
        boolean passed = percentage >= quiz.getPassingScorePercentage();
        return new Evaluation(score, maxScore, percentage, passed);
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record Evaluation(int score, int maxScore, double percentage, boolean passed) {
    }
}
