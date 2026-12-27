package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.QuizDtos.OptionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizSubmissionResponse;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.UpdateQuizRequest;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.AnswerOptionRepository;
import com.mephi.eduplatform.repository.QuestionRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class QuizIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private QuizService quizService;
    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private QuestionRepository questionRepository;
    @Autowired
    private AnswerOptionRepository answerOptionRepository;

    @Test
    void studentViewHidesCorrectFlagsWhileManagementViewShowsThem() {
        Fixture fixture = data.createCourseFixture();

        QuizResponse studentView = quizService.getQuiz(fixture.quiz().id());
        assertThat(studentView.title()).isEqualTo("Sample quiz");
        assertThat(studentView.moduleId()).isEqualTo(fixture.module1().id());
        assertThat(studentView.courseId()).isEqualTo(fixture.course().id());
        assertThat(studentView.passingScorePercentage()).isEqualTo(60);
        assertThat(studentView.questions()).hasSize(2);
        assertThat(studentView.questions().getFirst().options())
                .extracting(o -> o.getClass().getSimpleName())
                .containsOnly("OptionResponse");

        QuizManagementResponse managementView = quizService.getQuizForManagement(fixture.quiz().id());
        assertThat(managementView.questions()).hasSize(2);
        assertThat(managementView.questions().getFirst().options())
                .extracting(OptionManagementResponse::correct)
                .containsExactly(true, false, false);
        assertThat(managementView.questions().get(1).options())
                .extracting(OptionManagementResponse::correct)
                .containsExactly(true, true, false);
        assertThat(quizService.getByModule(fixture.module1().id()).id()).isEqualTo(fixture.quiz().id());
    }

    @Test
    void takingQuizScoresAnswersStoresMultipleAttemptsAndNotifiesStudent() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        Map<Long, List<Long>> correct = TestDataFactory.correctAnswers(fixture.quiz());
        QuizSubmissionResponse full = quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(correct));

        assertThat(full.score()).isEqualTo(30);
        assertThat(full.maxScore()).isEqualTo(30);
        assertThat(full.percentage()).isEqualTo(100.0);
        assertThat(full.passed()).isTrue();
        assertThat(full.studentId()).isEqualTo(fixture.student().id());
        assertThat(full.quizId()).isEqualTo(fixture.quiz().id());
        assertThat(full.takenAt()).isNotNull();

        QuestionManagementResponse firstQuestion = fixture.quiz().questions().getFirst();
        QuizSubmissionResponse partial = quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(Map.of(firstQuestion.id(), correct.get(firstQuestion.id()))));

        assertThat(partial.score()).isEqualTo(10);
        assertThat(partial.maxScore()).isEqualTo(30);
        assertThat(partial.percentage()).isEqualTo(33.33);
        assertThat(partial.passed()).isFalse();

        assertThat(quizService.listResultsByQuiz(fixture.quiz().id()))
                .extracting(QuizSubmissionResponse::id)
                .containsExactlyInAnyOrder(full.id(), partial.id());
        assertThat(quizService.listResultsByStudent(fixture.student().id()))
                .extracting(QuizSubmissionResponse::percentage)
                .containsExactlyInAnyOrder(100.0, 33.33);

        assertThat(notificationService.listByUser(fixture.student().id()))
                .filteredOn(n -> n.type() == NotificationType.QUIZ_RESULT)
                .hasSize(2)
                .anySatisfy(n -> assertThat(n.message()).contains("10 из 30").contains("33.33%"));
    }

    @Test
    void takingQuizRejectsNonEnrolledNonStudentAndMalformedAnswers() {
        Fixture fixture = data.createCourseFixture();
        Map<Long, List<Long>> correct = TestDataFactory.correctAnswers(fixture.quiz());

        assertThatThrownBy(() -> quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(correct)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не записан на курс");

        enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThatThrownBy(() -> quizService.takeQuiz(fixture.quiz().id(), fixture.teacher().id(),
                new TakeQuizRequest(correct)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не является студентом");

        assertThatThrownBy(() -> quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(Map.of(999_999L, List.of(1L)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не относится к тесту");

        Long optionFromSecondQuestion = fixture.quiz().questions().get(1).options().getFirst().id();
        assertThatThrownBy(() -> quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(Map.of(fixture.quiz().questions().getFirst().id(), List.of(optionFromSecondQuestion)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не относится к вопросу");

        assertThatThrownBy(() -> quizService.takeQuiz(999_999L, fixture.student().id(), new TakeQuizRequest(correct)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Тест");
    }

    @Test
    void quizCreationEnforcesOneQuizPerModuleAndQuestionRules() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> quizService.createQuiz(fixture.module1().id(), TestDataFactory.sampleQuizRequest()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже есть тест");

        QuizRequest twoCorrectForSingleChoice = new QuizRequest(
                "Invalid single", 10, 50,
                List.of(new QuestionRequest(
                        "Single choice with two correct options?", QuestionType.SINGLE_CHOICE, 5,
                        List.of(new OptionRequest("A", true), new OptionRequest("B", true)))));
        assertThatThrownBy(() -> quizService.createQuiz(fixture.module2().id(), twoCorrectForSingleChoice))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ровно один правильный вариант");

        QuizRequest noCorrectForMultiple = new QuizRequest(
                "Invalid multiple", 10, 50,
                List.of(new QuestionRequest(
                        "Multiple choice without correct options?", QuestionType.MULTIPLE_CHOICE, 5,
                        List.of(new OptionRequest("A", false), new OptionRequest("B", false)))));
        assertThatThrownBy(() -> quizService.createQuiz(fixture.module2().id(), noCorrectForMultiple))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("хотя бы один правильный вариант");

        QuizRequest duplicateOptions = new QuizRequest(
                "Invalid duplicates", 10, 50,
                List.of(new QuestionRequest(
                        "Duplicate options?", QuestionType.SINGLE_CHOICE, 5,
                        List.of(new OptionRequest("Same", true), new OptionRequest(" same ", false)))));
        assertThatThrownBy(() -> quizService.createQuiz(fixture.module2().id(), duplicateOptions))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не должны повторяться");

        QuizManagementResponse created = quizService.createQuiz(fixture.module2().id(), TestDataFactory.sampleQuizRequest());
        assertThat(created.moduleId()).isEqualTo(fixture.module2().id());
        assertThat(created.questions()).hasSize(2);
        assertThat(quizService.getByModule(fixture.module2().id()).title()).isEqualTo("Sample quiz");
    }

    @Test
    void questionCrudReplacesOptionsAndPreventsDeletingTheLastQuestion() {
        Fixture fixture = data.createCourseFixture();

        QuizManagementResponse updatedQuiz = quizService.updateQuiz(fixture.quiz().id(),
                new UpdateQuizRequest("Updated quiz title", 25, 70));
        assertThat(updatedQuiz.title()).isEqualTo("Updated quiz title");
        assertThat(updatedQuiz.timeLimitMinutes()).isEqualTo(25);
        assertThat(updatedQuiz.passingScorePercentage()).isEqualTo(70);

        QuestionManagementResponse added = quizService.addQuestion(fixture.quiz().id(), new QuestionRequest(
                "Third question",
                QuestionType.SINGLE_CHOICE,
                5,
                List.of(new OptionRequest("Yes", true), new OptionRequest("No", false))));
        assertThat(added.orderIndex()).isEqualTo(3);
        Long oldOptionId = added.options().getFirst().id();

        QuestionManagementResponse replaced = quizService.updateQuestion(added.id(), new QuestionRequest(
                "Third question updated",
                QuestionType.MULTIPLE_CHOICE,
                15,
                List.of(new OptionRequest("One", true),
                        new OptionRequest("Two", true),
                        new OptionRequest("Three", false))));
        assertThat(replaced.text()).isEqualTo("Third question updated");
        assertThat(replaced.type()).isEqualTo(QuestionType.MULTIPLE_CHOICE);
        assertThat(replaced.points()).isEqualTo(15);
        assertThat(replaced.options()).hasSize(3);
        assertThat(replaced.options()).extracting(OptionManagementResponse::id).doesNotContain(oldOptionId);
        assertThat(answerOptionRepository.existsById(oldOptionId)).isFalse();

        quizService.deleteQuestion(added.id());
        assertThat(questionRepository.existsById(added.id())).isFalse();
        assertThat(quizService.getQuizForManagement(fixture.quiz().id()).questions()).hasSize(2);

        quizService.deleteQuestion(fixture.quiz().questions().getFirst().id());
        assertThat(quizService.getQuizForManagement(fixture.quiz().id()).questions()).hasSize(1);

        Long lastQuestionId = fixture.quiz().questions().get(1).id();
        assertThatThrownBy(() -> quizService.deleteQuestion(lastQuestionId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("единственный вопрос");
        assertThat(questionRepository.existsById(lastQuestionId)).isTrue();
    }
}
