package com.mephi.eduplatform.service;

import com.mephi.eduplatform.entity.AnswerOption;
import com.mephi.eduplatform.entity.Question;
import com.mephi.eduplatform.entity.Quiz;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuizEvaluatorTest {

    private final QuizEvaluator evaluator = new QuizEvaluator();

    @Test
    void allCorrectAnswersGiveFullScoreAndPass() {
        Quiz quiz = buildQuiz(60,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 20, QuestionType.MULTIPLE_CHOICE, true, true, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(
                1L, List.of(100L),
                2L, List.of(200L, 201L)));

        assertThat(result.score()).isEqualTo(30);
        assertThat(result.maxScore()).isEqualTo(30);
        assertThat(result.percentage()).isEqualTo(100.0);
        assertThat(result.passed()).isTrue();
    }

    @Test
    void partialAnswersCalculatePercentageAndFailBelowThreshold() {
        Quiz quiz = buildQuiz(60,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 20, QuestionType.MULTIPLE_CHOICE, true, true, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(1L, List.of(100L)));

        assertThat(result.score()).isEqualTo(10);
        assertThat(result.maxScore()).isEqualTo(30);
        assertThat(result.percentage()).isEqualTo(33.33);
        assertThat(result.passed()).isFalse();
    }

    @Test
    void multipleChoiceRequiresExactSetOfCorrectOptions() {
        Quiz quiz = buildQuiz(50,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 20, QuestionType.MULTIPLE_CHOICE, true, true, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(
                1L, List.of(100L),
                2L, List.of(200L)));

        assertThat(result.score()).isEqualTo(10);
        assertThat(result.percentage()).isEqualTo(33.33);
        assertThat(result.passed()).isFalse();
    }

    @Test
    void singleChoiceQuestionWithSeveralSelectedOptionsGetsZeroPoints() {
        Quiz quiz = buildQuiz(10,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(1L, List.of(100L, 101L)));

        assertThat(result.score()).isZero();
        assertThat(result.percentage()).isZero();
        assertThat(result.passed()).isFalse();
    }

    @Test
    void unansweredQuestionsGetZeroPoints() {
        Quiz quiz = buildQuiz(60,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 20, QuestionType.MULTIPLE_CHOICE, true, true, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of());

        assertThat(result.score()).isZero();
        assertThat(result.maxScore()).isEqualTo(30);
        assertThat(result.percentage()).isZero();
        assertThat(result.passed()).isFalse();
    }

    @Test
    void passingIsInclusiveWhenPercentageEqualsThreshold() {
        Quiz quiz = buildQuiz(60,
                question(1L, 6, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 4, QuestionType.SINGLE_CHOICE, true, false, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(1L, List.of(100L)));

        assertThat(result.score()).isEqualTo(6);
        assertThat(result.maxScore()).isEqualTo(10);
        assertThat(result.percentage()).isEqualTo(60.0);
        assertThat(result.passed()).isTrue();
    }

    @Test
    void duplicateSelectedOptionIdsDoNotBreakExactMatch() {
        Quiz quiz = buildQuiz(50,
                question(1L, 10, QuestionType.MULTIPLE_CHOICE, true, true, false));

        QuizEvaluator.Evaluation result = evaluator.evaluate(quiz, Map.of(1L, List.of(100L, 101L, 100L)));

        assertThat(result.score()).isEqualTo(10);
        assertThat(result.passed()).isTrue();
    }

    @Test
    void unknownQuestionIdIsRejected() {
        Quiz quiz = buildQuiz(50, question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false));

        assertThatThrownBy(() -> evaluator.evaluate(quiz, Map.of(999L, List.of(100L))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не относится к тесту");
    }

    @Test
    void optionFromAnotherQuestionIsRejected() {
        Quiz quiz = buildQuiz(50,
                question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false),
                question(2L, 10, QuestionType.SINGLE_CHOICE, true, false, false));

        assertThatThrownBy(() -> evaluator.evaluate(quiz, Map.of(1L, List.of(200L))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не относится к вопросу");
    }

    @Test
    void nullOptionIdIsRejected() {
        Quiz quiz = buildQuiz(50, question(1L, 10, QuestionType.SINGLE_CHOICE, true, false, false));
        Map<Long, List<Long>> answers = new java.util.HashMap<>();
        answers.put(1L, java.util.Arrays.asList(100L, null));

        assertThatThrownBy(() -> evaluator.evaluate(quiz, answers))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не указан");
    }

    @Test
    void quizWithoutQuestionsIsRejected() {
        Quiz quiz = buildQuiz(50);

        assertThatThrownBy(() -> evaluator.evaluate(quiz, Map.of()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("нет вопросов");
    }

    private Quiz buildQuiz(int passingScorePercentage, Question... questions) {
        Quiz quiz = new Quiz();
        quiz.setId(1L);
        quiz.setTitle("Unit test quiz");
        quiz.setTimeLimitMinutes(10);
        quiz.setPassingScorePercentage(passingScorePercentage);
        for (Question question : questions) {
            quiz.addQuestion(question);
        }
        return quiz;
    }

    private Question question(long id, int points, QuestionType type, boolean... correctFlags) {
        Question question = new Question();
        question.setId(id);
        question.setText("Question " + id);
        question.setType(type);
        question.setPoints(points);
        question.setOrderIndex((int) id);
        for (int i = 0; i < correctFlags.length; i++) {
            AnswerOption option = new AnswerOption();
            option.setId(id * 100 + i);
            option.setText("Option " + i);
            option.setCorrect(correctFlags[i]);
            option.setOrderIndex(i + 1);
            question.addOption(option);
        }
        return question;
    }
}
