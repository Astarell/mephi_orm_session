package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.AnswerOption;
import com.mephi.eduplatform.entity.Question;
import com.mephi.eduplatform.entity.Quiz;
import com.mephi.eduplatform.entity.QuizSubmission;
import com.mephi.eduplatform.entity.enums.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@NoArgsConstructor
public final class QuizDtos {

    public record OptionRequest(
            @NotBlank @Size(max = 500) String text,
            @NotNull Boolean correct
    ) {
    }

    public record QuestionRequest(
            @NotBlank @Size(max = 4000) String text,
            @NotNull QuestionType type,
            @NotNull @Positive @Max(100) Integer points,
            @NotNull @Size(min = 2, max = 10) List<@Valid OptionRequest> options
    ) {
    }

    public record QuizRequest(
            @NotBlank @Size(max = 200) String title,
            @NotNull @Positive @Max(600) Integer timeLimitMinutes,
            @NotNull @Min(1) @Max(100) Integer passingScorePercentage,
            @NotNull @Size(min = 1, max = 100) List<@Valid QuestionRequest> questions
    ) {
    }

    public record UpdateQuizRequest(
            @NotBlank @Size(max = 200) String title,
            @NotNull @Positive @Max(600) Integer timeLimitMinutes,
            @NotNull @Min(1) @Max(100) Integer passingScorePercentage
    ) {
    }

    public record TakeQuizRequest(
            @NotNull Map<Long, List<Long>> answers
    ) {
    }

    public record OptionResponse(
            Long id,
            String text
    ) {
        public static OptionResponse from(AnswerOption option) {
            return new OptionResponse(option.getId(), option.getText());
        }
    }

    public record QuestionResponse(
            Long id,
            String text,
            QuestionType type,
            int points,
            List<OptionResponse> options
    ) {
        public static QuestionResponse from(Question question) {
            return new QuestionResponse(
                    question.getId(),
                    question.getText(),
                    question.getType(),
                    question.getPoints(),
                    question.getOptions().stream().map(OptionResponse::from).toList()
            );
        }
    }

    public record QuizResponse(
            Long id,
            Long moduleId,
            Long courseId,
            String courseTitle,
            String title,
            Integer timeLimitMinutes,
            Integer passingScorePercentage,
            List<QuestionResponse> questions
    ) {
        public static QuizResponse from(Quiz quiz) {
            return new QuizResponse(
                    quiz.getId(),
                    quiz.getModule().getId(),
                    quiz.getModule().getCourse().getId(),
                    quiz.getModule().getCourse().getTitle(),
                    quiz.getTitle(),
                    quiz.getTimeLimitMinutes(),
                    quiz.getPassingScorePercentage(),
                    quiz.getQuestions().stream().map(QuestionResponse::from).toList()
            );
        }
    }

    public record OptionManagementResponse(
            Long id,
            String text,
            boolean correct
    ) {
        public static OptionManagementResponse from(AnswerOption option) {
            return new OptionManagementResponse(option.getId(), option.getText(), option.isCorrect());
        }
    }

    public record QuestionManagementResponse(
            Long id,
            String text,
            QuestionType type,
            int points,
            int orderIndex,
            List<OptionManagementResponse> options
    ) {
        public static QuestionManagementResponse from(Question question) {
            return new QuestionManagementResponse(
                    question.getId(),
                    question.getText(),
                    question.getType(),
                    question.getPoints(),
                    question.getOrderIndex(),
                    question.getOptions().stream().map(OptionManagementResponse::from).toList()
            );
        }
    }

    public record QuizManagementResponse(
            Long id,
            Long moduleId,
            String title,
            Integer timeLimitMinutes,
            Integer passingScorePercentage,
            List<QuestionManagementResponse> questions
    ) {
        public static QuizManagementResponse from(Quiz quiz) {
            return new QuizManagementResponse(
                    quiz.getId(),
                    quiz.getModule().getId(),
                    quiz.getTitle(),
                    quiz.getTimeLimitMinutes(),
                    quiz.getPassingScorePercentage(),
                    quiz.getQuestions().stream().map(QuestionManagementResponse::from).toList()
            );
        }
    }

    public record QuizSubmissionResponse(
            Long id,
            Long quizId,
            String quizTitle,
            Long studentId,
            String studentName,
            int score,
            int maxScore,
            double percentage,
            boolean passed,
            Instant takenAt
    ) {
        public static QuizSubmissionResponse from(QuizSubmission submission) {
            return new QuizSubmissionResponse(
                    submission.getId(),
                    submission.getQuiz().getId(),
                    submission.getQuiz().getTitle(),
                    submission.getStudent().getId(),
                    submission.getStudent().getName(),
                    submission.getScore(),
                    submission.getMaxScore(),
                    submission.getPercentage(),
                    submission.isPassed(),
                    submission.getTakenAt()
            );
        }
    }
}
