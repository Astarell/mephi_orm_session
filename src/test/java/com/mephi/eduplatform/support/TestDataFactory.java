package com.mephi.eduplatform.support;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryRequest;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.LessonResponse;
import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.UserDtos.CreateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UserResponse;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.service.AssignmentService;
import com.mephi.eduplatform.service.CategoryService;
import com.mephi.eduplatform.service.CourseService;
import com.mephi.eduplatform.service.LessonService;
import com.mephi.eduplatform.service.ModuleService;
import com.mephi.eduplatform.service.QuizService;
import com.mephi.eduplatform.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class TestDataFactory {

    private static final AtomicLong SEQUENCE = new AtomicLong();

    @Autowired
    private UserService userService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CourseService courseService;

    @Autowired
    private ModuleService moduleService;

    @Autowired
    private LessonService lessonService;

    @Autowired
    private AssignmentService assignmentService;

    @Autowired
    private QuizService quizService;

    public Fixture createCourseFixture() {
        long n = SEQUENCE.incrementAndGet();

        UserResponse teacher = userService.create(new CreateUserRequest(
                "Teacher " + n, "teacher" + n + "@test.local", Role.TEACHER,
                "Teacher bio " + n, null, "+7 900 000-00-0" + (n % 10)));
        UserResponse student = userService.create(new CreateUserRequest(
                "Student " + n, "student" + n + "@test.local", Role.STUDENT,
                "Student bio " + n, null, null));
        UserResponse secondStudent = userService.create(new CreateUserRequest(
                "Second Student " + n, "student-b" + n + "@test.local", Role.STUDENT,
                null, null, null));

        CategoryResponse category = categoryService.create(new CategoryRequest(
                "Category " + n, "Category description " + n));

        CourseResponse course = courseService.create(new CourseRequest(
                "Course " + n,
                "Course description " + n,
                category.id(),
                teacher.id(),
                20,
                LocalDate.now().plusDays(14),
                true,
                Set.of("Java", "tag-" + n)));

        ModuleResponse module1 = moduleService.addModule(course.id(), new ModuleRequest(
                "Module 1 of course " + n, "First module", 1));
        ModuleResponse module2 = moduleService.addModule(course.id(), new ModuleRequest(
                "Module 2 of course " + n, "Second module", 2));

        LessonResponse lesson1 = lessonService.addLesson(module1.id(), new LessonRequest(
                "Lesson 1 of module 1", "Lesson content 1", "https://example.com/video/1", 1));
        LessonResponse lesson2 = lessonService.addLesson(module1.id(), new LessonRequest(
                "Lesson 2 of module 1", "Lesson content 2", null, 2));
        lessonService.addLesson(module2.id(), new LessonRequest(
                "Lesson 1 of module 2", "Lesson content 3", null, 1));

        AssignmentResponse assignment = assignmentService.create(lesson2.id(), new AssignmentRequest(
                "Homework " + n,
                "Solve the homework task " + n,
                Instant.now().plus(7, ChronoUnit.DAYS),
                100));

        QuizManagementResponse quiz = quizService.createQuiz(module1.id(), sampleQuizRequest());

        return new Fixture(teacher, student, secondStudent, category, course, module1, module2,
                lesson1, lesson2, assignment, quiz);
    }

    public static QuizRequest sampleQuizRequest() {
        return new QuizRequest(
                "Sample quiz", 15, 60,
                List.of(
                        new QuestionRequest(
                                "Single choice question?",
                                QuestionType.SINGLE_CHOICE, 10,
                                List.of(new OptionRequest("Correct", true),
                                        new OptionRequest("Wrong 1", false),
                                        new OptionRequest("Wrong 2", false))),
                        new QuestionRequest(
                                "Multiple choice question?",
                                QuestionType.MULTIPLE_CHOICE, 20,
                                List.of(new OptionRequest("Correct A", true),
                                        new OptionRequest("Correct B", true),
                                        new OptionRequest("Wrong", false)))));
    }

    public static Map<Long, List<Long>> correctAnswers(QuizManagementResponse quiz) {
        return quiz.questions().stream().collect(Collectors.toMap(
                QuestionManagementResponse::id,
                question -> question.options().stream()
                        .filter(OptionManagementResponse::correct)
                        .map(OptionManagementResponse::id)
                        .toList(),
                (first, second) -> first,
                LinkedHashMap::new));
    }

    public static Long firstWrongOptionId(QuizManagementResponse quiz, int questionIndex) {
        QuestionManagementResponse question = quiz.questions().get(questionIndex);
        return question.options().stream()
                .filter(option -> !option.correct())
                .findFirst()
                .orElseThrow()
                .id();
    }

    public void cleanup(Fixture fixture) {
        try {
            courseService.delete(fixture.course().id());
        } catch (RuntimeException ignored) {

        }
        for (UserResponse user : List.of(fixture.teacher(), fixture.student(), fixture.secondStudent())) {
            try {
                userService.delete(user.id());
            } catch (RuntimeException ignored) {

            }
        }
        try {
            categoryService.delete(fixture.category().id());
        } catch (RuntimeException ignored) {

        }
    }

    public record Fixture(
            UserResponse teacher,
            UserResponse student,
            UserResponse secondStudent,
            CategoryResponse category,
            CourseResponse course,
            ModuleResponse module1,
            ModuleResponse module2,
            LessonResponse lesson1,
            LessonResponse lesson2,
            AssignmentResponse assignment,
            QuizManagementResponse quiz
    ) {
    }
}
