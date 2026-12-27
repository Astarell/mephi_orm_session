package com.mephi.eduplatform.config;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuestionManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizManagementResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.dto.UserDtos.CreateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UserResponse;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.repository.UserRepository;
import com.mephi.eduplatform.service.AssignmentService;
import com.mephi.eduplatform.service.CategoryService;
import com.mephi.eduplatform.service.CourseService;
import com.mephi.eduplatform.service.EnrollmentService;
import com.mephi.eduplatform.service.LessonProgressService;
import com.mephi.eduplatform.service.LessonService;
import com.mephi.eduplatform.service.ModuleService;
import com.mephi.eduplatform.service.QuizService;
import com.mephi.eduplatform.service.ReviewService;
import com.mephi.eduplatform.service.SubmissionService;
import com.mephi.eduplatform.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "app", name = "seed-data", havingValue = "true")
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final UserService userService;
    private final CategoryService categoryService;
    private final CourseService courseService;
    private final ModuleService moduleService;
    private final LessonService lessonService;
    private final AssignmentService assignmentService;
    private final SubmissionService submissionService;
    private final QuizService quizService;
    private final EnrollmentService enrollmentService;
    private final ReviewService reviewService;
    private final LessonProgressService lessonProgressService;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Demo data seeding skipped: users table is not empty");
            return;
        }
        log.info("Empty database detected, seeding demo data...");
        seed();
        log.info("Demo data seeded successfully");
    }

    private void seed() {
        UserResponse admin = userService.create(new CreateUserRequest(
                "Администратор платформы", "admin@edu.local", Role.ADMIN,
                "Управляет справочниками и пользователями платформы.", null, null));
        UserResponse teacherJava = userService.create(new CreateUserRequest(
                "Иван Петров", "ivan.petrov@edu.local", Role.TEACHER,
                "Преподаватель Java, Spring и Hibernate. Практикующий backend-разработчик.",
                "https://example.com/avatars/ivan.png", "+7 900 100-10-01"));
        UserResponse teacherWeb = userService.create(new CreateUserRequest(
                "Анна Смирнова", "anna.smirnova@edu.local", Role.TEACHER,
                "Преподаватель веб-разработки и проектирования REST API.",
                "https://example.com/avatars/anna.png", "+7 900 200-20-02"));
        UserResponse studentAlexey = userService.create(new CreateUserRequest(
                "Алексей Соколов", "alexey.sokolov@edu.local", Role.STUDENT,
                "Студент 3 курса, изучаю backend-разработку на Java.", null, null));
        UserResponse studentMaria = userService.create(new CreateUserRequest(
                "Мария Кузнецова", "maria.kuznetsova@edu.local", Role.STUDENT,
                "Студентка 2 курса, интересуюсь базами данных и ORM.", null, null));
        UserResponse studentDmitry = userService.create(new CreateUserRequest(
                "Дмитрий Волков", "dmitry.volkov@edu.local", Role.STUDENT,
                "Студент 4 курса, готовлюсь к стажировке Java-разработчиком.", null, null));

        var databases = categoryService.create(new CategoryRequest(
                "Базы данных", "Реляционные СУБД, SQL, ORM и проектирование схем данных"));
        var programming = categoryService.create(new CategoryRequest(
                "Программирование", "Java, алгоритмы, Spring и backend-разработка"));
        var web = categoryService.create(new CategoryRequest(
                "Веб-разработка", "HTTP, REST API, фронтенд и интеграция сервисов"));

        CourseResponse hibernate = courseService.create(new CourseRequest(
                "Основы Hibernate и JPA",
                "Практический курс о том, как Hibernate/JPA отображают объектную модель на реляционную БД: "
                        + "сущности, связи 1:1, 1:M и M:N, каскады, ленивая загрузка, JPQL и JOIN FETCH.",
                databases.id(), teacherJava.id(), 24, LocalDate.now().plusDays(30), true,
                Set.of("Java", "Hibernate", "JPA", "PostgreSQL")));

        var module1 = moduleService.addModule(hibernate.id(), new ModuleRequest(
                "Модуль 1. Сущности и связи",
                "Аннотации @Entity, @Id, @OneToMany, @ManyToOne, @OneToOne, @ManyToMany и стратегии загрузки.",
                1));
        var ormLesson = lessonService.addLesson(module1.id(), new LessonRequest(
                "Введение в ORM и JPA",
                "ORM (Object-Relational Mapping) связывает объекты Java с таблицами реляционной БД. "
                        + "В уроке разбираются EntityManager, Persistence Context, жизненный цикл сущностей "
                        + "и базовые аннотации JPA.",
                "https://example.com/video/orm-intro", 1));
        var relationsLesson = lessonService.addLesson(module1.id(), new LessonRequest(
                "Связи между сущностями",
                "Рассматриваем владеющую и обратную стороны связей, mappedBy, @JoinColumn, @JoinTable, "
                        + "каскадные операции и orphanRemoval на примере учебной платформы.",
                "https://example.com/video/entity-relations", 2));

        var module2 = moduleService.addModule(hibernate.id(), new ModuleRequest(
                "Модуль 2. Запросы и производительность",
                "JPQL, JOIN FETCH, EntityGraph, проблема N+1 и осознанная работа с ленивой загрузкой.",
                2));
        var jpqlLesson = lessonService.addLesson(module2.id(), new LessonRequest(
                "JPQL и JOIN FETCH",
                "Язык запросов JPQL оперирует сущностями и их связями. JOIN FETCH позволяет загрузить "
                        + "связанные коллекции одним запросом и избежать N+1.",
                "https://example.com/video/jpql-join-fetch", 1));
        var lazyLesson = lessonService.addLesson(module2.id(), new LessonRequest(
                "Lazy Loading на практике",
                "Ленивые коллекции - это прокси Hibernate. Вне активной сессии обращение к ним приводит "
                        + "к LazyInitializationException. Разбираем open-in-view, транзакционные границы, "
                        + "JOIN FETCH и EntityGraph.",
                "https://example.com/video/lazy-loading", 2));

        var projectAssignment = assignmentService.create(relationsLesson.id(), new AssignmentRequest(
                "Спроектировать модель учебной платформы",
                "Опишите 15–20 сущностей JPA для учебной платформы. Для каждой связи укажите владеющую сторону, "
                        + "fetch-тип и каскады. Объясните, какие коллекции должны оставаться ленивыми.",
                Instant.now().plus(7, ChronoUnit.DAYS), 100));
        var nPlusOneAssignment = assignmentService.create(lazyLesson.id(), new AssignmentRequest(
                "Устранить проблему N+1 запросов",
                "Дан сервис, который загружает список курсов и для каждого обращается к модулям. "
                        + "Перепишите его с использованием JOIN FETCH или EntityGraph и объясните выбор.",
                Instant.now().plus(10, ChronoUnit.DAYS), 50));

        QuizManagementResponse hibernateQuiz = quizService.createQuiz(module1.id(), new QuizRequest(
                "Тест по модулю 1: сущности и связи", 15, 60,
                List.of(
                        new QuestionRequest(
                                "Какой тип выборки Hibernate использует по умолчанию для связи @OneToMany?",
                                QuestionType.SINGLE_CHOICE, 10,
                                List.of(new OptionRequest("LAZY", true),
                                        new OptionRequest("EAGER", false),
                                        new OptionRequest("Всегда JOIN", false))),
                        new QuestionRequest(
                                "Какие способы помогают получить связанные данные без LazyInitializationException?",
                                QuestionType.MULTIPLE_CHOICE, 20,
                                List.of(new OptionRequest("JOIN FETCH в JPQL", true),
                                        new OptionRequest("Обращение к коллекции внутри активной транзакции", true),
                                        new OptionRequest("EntityGraph", true),
                                        new OptionRequest("Обращение к ленивой коллекции после закрытия сессии", false))),
                        new QuestionRequest(
                                "Что делает orphanRemoval = true у коллекции @OneToMany?",
                                QuestionType.SINGLE_CHOICE, 10,
                                List.of(new OptionRequest("Удаляет дочернюю сущность при удалении из коллекции", true),
                                        new OptionRequest("Загружает коллекцию сразу вместе с родителем", false),
                                        new OptionRequest("Запрещает каскадное удаление", false))))));

        EnrollmentResponse alexeyEnrollment = enrollmentService.enroll(hibernate.id(), studentAlexey.id());
        EnrollmentResponse mariaEnrollment = enrollmentService.enroll(hibernate.id(), studentMaria.id());
        enrollmentService.enroll(hibernate.id(), studentDmitry.id());

        var projectSubmission = submissionService.submit(projectAssignment.id(), studentAlexey.id(),
                new SubmissionRequest("""
                        Модель данных: User, Profile, Category, Course, Tag, Module, Lesson, Assignment,
                        Submission, Quiz, Question, AnswerOption, QuizSubmission, Enrollment, CourseReview,
                        Certificate, Notification, LessonProgress. Связи 1:1: User-Profile, Module-Quiz,
                        Enrollment-Certificate. M:N реализованы через Enrollment, Submission, QuizSubmission
                        и таблицу course_tag. Все коллекции - LAZY, владеющая сторона у @ManyToOne.
                        """));
        submissionService.grade(projectSubmission.id(), new GradeRequest(92,
                "Модель спроектирована корректно. Обратите внимание на владеющую сторону у @OneToOne."));

        submissionService.submit(nPlusOneAssignment.id(), studentMaria.id(),
                new SubmissionRequest("""
                        Заменил обращение к course.getModules() на запрос с JOIN FETCH:
                        select distinct c from Course c left join fetch c.modules.
                        Для пагинации использовал бы @EntityGraph или два запроса.
                        """));

        Map<Long, List<Long>> perfectAnswers = hibernateQuiz.questions().stream()
                .collect(Collectors.toMap(
                        QuestionManagementResponse::id,
                        question -> question.options().stream()
                                .filter(OptionManagementResponse::correct)
                                .map(OptionManagementResponse::id)
                                .toList(),
                        (first, second) -> first,
                        LinkedHashMap::new));
        quizService.takeQuiz(hibernateQuiz.id(), studentAlexey.id(), new TakeQuizRequest(perfectAnswers));
        lessonProgressService.completeLesson(ormLesson.id(), studentAlexey.id());

        enrollmentService.complete(mariaEnrollment.id());
        reviewService.addReview(hibernate.id(), studentMaria.id(), new ReviewRequest(5,
                "Отличный курс: много практики с ленивой загрузкой и понятные примеры JPQL."));

        CourseResponse restCourse = courseService.create(new CourseRequest(
                "Spring Boot: проектирование REST API",
                "Создание REST-сервиса на Spring Boot: контроллеры, DTO, валидация, централизованная "
                        + "обработка ошибок, документация OpenAPI и тестирование.",
                web.id(), teacherWeb.id(), 18, LocalDate.now().plusDays(21), true,
                Set.of("Java", "Spring", "REST", "Docker")));

        var restModule = moduleService.addModule(restCourse.id(), new ModuleRequest(
                "Модуль 1. Основы Spring Boot", "Структура приложения, DI, MVC и первые эндпойнты.", 1));
        var restLesson = lessonService.addLesson(restModule.id(), new LessonRequest(
                "Структура Spring Boot приложения",
                "Разбираем стартеры, автоконфигурацию, слои controller/service/repository и то, "
                        + "как Spring Boot управляет транзакциями и пулом соединений.",
                "https://example.com/video/spring-boot-structure", 1));

        assignmentService.create(restLesson.id(), new AssignmentRequest(
                "Спроектировать REST-контроллер для курсов",
                "Опишите набор эндпойнтов для CRUD курсов: методы HTTP, коды ответов, DTO запросов и ответов, "
                        + "а также формат ошибок валидации.",
                Instant.now().plus(14, ChronoUnit.DAYS), 100));

        QuizManagementResponse restQuiz = quizService.createQuiz(restModule.id(), new QuizRequest(
                "Тест по основам Spring Boot", 10, 50,
                List.of(new QuestionRequest(
                        "Какая аннотация обозначает REST-контроллер, методы которого возвращают данные в теле ответа?",
                        QuestionType.SINGLE_CHOICE, 10,
                        List.of(new OptionRequest("@RestController", true),
                                new OptionRequest("@Entity", false),
                                new OptionRequest("@Repository", false))))));

        enrollmentService.enroll(restCourse.id(), studentDmitry.id());
        Map<Long, List<Long>> restAnswers = Map.of(
                restQuiz.questions().getFirst().id(),
                List.of(restQuiz.questions().getFirst().options().stream()
                        .filter(OptionManagementResponse::correct)
                        .findFirst()
                        .orElseThrow()
                        .id()));
        quizService.takeQuiz(restQuiz.id(), studentDmitry.id(), new TakeQuizRequest(restAnswers));

        log.info("""
                        Seeded demo data:
                          users: admin=#{}, teachers=#{} and #{}, students=#{} / #{} / #{}
                          categories: #{} / #{} / #{}
                          courses: #{} '{}' and #{} '{}'
                          enrollments: #{} (Alexey, active), #{} (Maria, completed + certificate), #{} (Dmitry, REST)
                        """,
                admin.id(), teacherJava.id(), teacherWeb.id(),
                studentAlexey.id(), studentMaria.id(), studentDmitry.id(),
                databases.id(), programming.id(), web.id(),
                hibernate.id(), hibernate.title(), restCourse.id(), restCourse.title(),
                alexeyEnrollment.id(), mariaEnrollment.id(), restCourse.id());
    }
}
