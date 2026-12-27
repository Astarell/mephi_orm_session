package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.QuizDtos.OptionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizSubmissionResponse;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.UpdateQuizRequest;
import com.mephi.eduplatform.entity.AnswerOption;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.entity.Question;
import com.mephi.eduplatform.entity.Quiz;
import com.mephi.eduplatform.entity.QuizSubmission;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.ModuleRepository;
import com.mephi.eduplatform.repository.QuestionRepository;
import com.mephi.eduplatform.repository.QuizRepository;
import com.mephi.eduplatform.repository.QuizSubmissionRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuizService {

    private final QuizRepository quizRepository;
    private final ModuleRepository moduleRepository;
    private final QuestionRepository questionRepository;
    private final QuizSubmissionRepository quizSubmissionRepository;
    private final UserRepository userRepository;
    private final EnrollmentPolicy enrollmentPolicy;
    private final NotificationService notificationService;
    private final QuizEvaluator quizEvaluator;

    @Transactional
    public QuizManagementResponse createQuiz(Long moduleId, QuizRequest request) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль", moduleId));
        if (module.getQuiz() != null || quizRepository.existsByModuleId(moduleId)) {
            throw new ConflictException("У модуля #" + moduleId + " уже есть тест");
        }
        if (request.questions() == null || request.questions().isEmpty()) {
            throw new BadRequestException("Тест должен содержать хотя бы один вопрос");
        }

        Quiz quiz = new Quiz();
        quiz.setModule(module);
        quiz.setTitle(request.title().trim());
        quiz.setTimeLimitMinutes(request.timeLimitMinutes());
        quiz.setPassingScorePercentage(request.passingScorePercentage());

        int questionOrder = 1;
        for (QuestionRequest questionRequest : request.questions()) {
            Question question = buildQuestion(questionRequest, questionOrder++);
            quiz.addQuestion(question);
        }
        module.setQuiz(quiz);

        Quiz saved = quizRepository.saveAndFlush(quiz);
        log.info("Quiz #{} '{}' created for module #{} ({} question(s))",
                saved.getId(), saved.getTitle(), moduleId, saved.getQuestions().size());
        return QuizManagementResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public QuizResponse getQuiz(Long id) {
        return QuizResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public QuizManagementResponse getQuizForManagement(Long id) {
        return QuizManagementResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public QuizResponse getByModule(Long moduleId) {
        Quiz quiz = quizRepository.findByModuleId(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Тест для модуля #" + moduleId + " не найден"));
        return QuizResponse.from(quiz);
    }

    @Transactional
    public QuizManagementResponse updateQuiz(Long id, UpdateQuizRequest request) {
        Quiz quiz = getEntity(id);
        quiz.setTitle(request.title().trim());
        quiz.setTimeLimitMinutes(request.timeLimitMinutes());
        quiz.setPassingScorePercentage(request.passingScorePercentage());
        Quiz saved = quizRepository.saveAndFlush(quiz);
        log.info("Quiz #{} updated", id);
        return QuizManagementResponse.from(saved);
    }

    @Transactional
    public QuestionManagementResponse addQuestion(Long quizId, QuestionRequest request) {
        Quiz quiz = getEntity(quizId);
        int orderIndex = questionRepository.findTopByQuizIdOrderByOrderIndexDesc(quizId)
                .map(question -> question.getOrderIndex() + 1)
                .orElse(1);
        Question question = buildQuestion(request, orderIndex);
        quiz.addQuestion(question);
        Question saved = questionRepository.saveAndFlush(question);
        log.info("Question #{} added to quiz #{}", saved.getId(), quizId);
        return QuestionManagementResponse.from(saved);
    }

    @Transactional
    public QuestionManagementResponse updateQuestion(Long questionId, QuestionRequest request) {
        Question question = getQuestionEntity(questionId);
        validateQuestionRequest(request);

        question.setText(request.text().trim());
        question.setType(request.type());
        question.setPoints(request.points());

        question.getOptions().clear();
        int optionOrder = 1;
        for (OptionRequest optionRequest : request.options()) {
            AnswerOption option = new AnswerOption();
            option.setText(optionRequest.text().trim());
            option.setCorrect(Boolean.TRUE.equals(optionRequest.correct()));
            option.setOrderIndex(optionOrder++);
            question.addOption(option);
        }

        Question saved = questionRepository.saveAndFlush(question);
        log.info("Question #{} updated with {} option(s)", questionId, saved.getOptions().size());
        return QuestionManagementResponse.from(saved);
    }

    @Transactional
    public void deleteQuestion(Long questionId) {
        Question question = getQuestionEntity(questionId);
        Quiz quiz = question.getQuiz();
        if (quiz.getQuestions().size() <= 1) {
            throw new ConflictException("Нельзя удалить единственный вопрос теста #" + quiz.getId());
        }
        quiz.removeQuestion(question);
        questionRepository.delete(question);
        questionRepository.flush();
        log.info("Question #{} deleted from quiz #{}", questionId, quiz.getId());
    }

    @Transactional
    public void deleteQuiz(Long quizId) {
        Quiz quiz = getEntity(quizId);
        Module module = quiz.getModule();

        module.setQuiz(null);
        quizRepository.delete(quiz);
        quizRepository.flush();
        log.info("Quiz #{} deleted with questions, options and results", quizId);
    }

    @Transactional
    public QuizSubmissionResponse takeQuiz(Long quizId, Long studentId, TakeQuizRequest request) {
        Quiz quiz = getEntity(quizId);
        Long courseId = quiz.getModule().getCourse().getId();
        User student = enrollmentPolicy.requireStudent(studentId);
        enrollmentPolicy.requireEnrollment(studentId, courseId);

        QuizEvaluator.Evaluation evaluation = quizEvaluator.evaluate(quiz, request.answers());

        QuizSubmission submission = new QuizSubmission();
        quiz.addSubmission(submission);
        submission.setStudent(student);
        submission.setScore(evaluation.score());
        submission.setMaxScore(evaluation.maxScore());
        submission.setPercentage(evaluation.percentage());
        submission.setPassed(evaluation.passed());
        submission.setTakenAt(Instant.now());
        QuizSubmission saved = quizSubmissionRepository.saveAndFlush(submission);

        String verdict = evaluation.passed() ? "тест пройден" : "тест не пройден";
        notificationService.notify(student, NotificationType.QUIZ_RESULT,
                "Результат теста",
                "Тест «" + quiz.getTitle() + "»: " + evaluation.score() + " из " + evaluation.maxScore()
                        + " (" + evaluation.percentage() + "%), " + verdict + ".");
        log.info("Student #{} took quiz #{}: {}/{} ({}%), passed={}", studentId, quizId,
                evaluation.score(), evaluation.maxScore(), evaluation.percentage(), evaluation.passed());
        return QuizSubmissionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<QuizSubmissionResponse> listResultsByQuiz(Long quizId) {
        if (!quizRepository.existsById(quizId)) {
            throw new ResourceNotFoundException("Тест", quizId);
        }
        return quizSubmissionRepository.findByQuizIdOrderByTakenAtDesc(quizId).stream()
                .map(QuizSubmissionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<QuizSubmissionResponse> listResultsByStudent(Long studentId) {
        if (!userRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Пользователь", studentId);
        }
        return quizSubmissionRepository.findByStudentIdOrderByTakenAtDesc(studentId).stream()
                .map(QuizSubmissionResponse::from)
                .toList();
    }

    private Question buildQuestion(QuestionRequest request, int orderIndex) {
        validateQuestionRequest(request);
        Question question = new Question();
        question.setQuiz(null);
        question.setText(request.text().trim());
        question.setType(request.type());
        question.setPoints(request.points());
        question.setOrderIndex(orderIndex);

        int optionOrder = 1;
        for (OptionRequest optionRequest : request.options()) {
            AnswerOption option = new AnswerOption();
            option.setText(optionRequest.text().trim());
            option.setCorrect(Boolean.TRUE.equals(optionRequest.correct()));
            option.setOrderIndex(optionOrder++);
            question.addOption(option);
        }
        return question;
    }

    private void validateQuestionRequest(QuestionRequest request) {
        if (request == null) {
            throw new BadRequestException("Вопрос не может быть пустым");
        }
        if (request.type() == null) {
            throw new BadRequestException("Не указан тип вопроса");
        }
        if (request.text() == null || request.text().isBlank()) {
            throw new BadRequestException("Текст вопроса не может быть пустым");
        }
        if (request.points() == null || request.points() <= 0) {
            throw new BadRequestException("Количество баллов за вопрос должно быть положительным");
        }
        if (request.options() == null || request.options().size() < 2) {
            throw new BadRequestException("Вопрос должен содержать минимум два варианта ответа");
        }

        Set<String> normalizedTexts = new HashSet<>();
        int correctCount = 0;
        for (OptionRequest option : request.options()) {
            if (option == null || option.text() == null || option.text().isBlank()) {
                throw new BadRequestException("Текст варианта ответа не может быть пустым");
            }
            String normalized = option.text().trim().toLowerCase(Locale.ROOT);
            if (!normalizedTexts.add(normalized)) {
                throw new BadRequestException("Варианты ответа не должны повторяться: '" + option.text().trim() + "'");
            }
            if (Boolean.TRUE.equals(option.correct())) {
                correctCount++;
            }
        }

        if (request.type() == QuestionType.SINGLE_CHOICE && correctCount != 1) {
            throw new BadRequestException("Вопрос типа SINGLE_CHOICE должен иметь ровно один правильный вариант");
        }
        if (request.type() == QuestionType.MULTIPLE_CHOICE && correctCount < 1) {
            throw new BadRequestException("Вопрос типа MULTIPLE_CHOICE должен иметь хотя бы один правильный вариант");
        }
    }

    private Quiz getEntity(Long id) {
        return quizRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Тест", id));
    }

    private Question getQuestionEntity(Long id) {
        return questionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Вопрос", id));
    }
}
