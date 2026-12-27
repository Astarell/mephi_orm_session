package com.mephi.eduplatform.repository;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryRequest;
import com.mephi.eduplatform.dto.CatalogDtos.TagRequest;
import com.mephi.eduplatform.dto.CatalogDtos.TagResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizSubmissionResponse;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.dto.UserDtos.CreateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UpdateUserRequest;
import com.mephi.eduplatform.dto.UserDtos.UserResponse;
import com.mephi.eduplatform.entity.Category;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Lesson;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.entity.Profile;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.service.AssignmentService;
import com.mephi.eduplatform.service.CategoryService;
import com.mephi.eduplatform.service.CourseService;
import com.mephi.eduplatform.service.EnrollmentService;
import com.mephi.eduplatform.service.LessonProgressService;
import com.mephi.eduplatform.service.QuizService;
import com.mephi.eduplatform.service.ReviewService;
import com.mephi.eduplatform.service.SubmissionService;
import com.mephi.eduplatform.service.TagService;
import com.mephi.eduplatform.service.UserService;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class RepositoryCrudIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private TagRepository tagRepository;
    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private ModuleRepository moduleRepository;
    @Autowired
    private LessonRepository lessonRepository;
    @Autowired
    private AssignmentRepository assignmentRepository;
    @Autowired
    private SubmissionRepository submissionRepository;
    @Autowired
    private QuizRepository quizRepository;
    @Autowired
    private QuestionRepository questionRepository;
    @Autowired
    private AnswerOptionRepository answerOptionRepository;
    @Autowired
    private QuizSubmissionRepository quizSubmissionRepository;
    @Autowired
    private EnrollmentRepository enrollmentRepository;
    @Autowired
    private CertificateRepository certificateRepository;
    @Autowired
    private CourseReviewRepository courseReviewRepository;
    @Autowired
    private LessonProgressRepository lessonProgressRepository;
    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserService userService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private TagService tagService;
    @Autowired
    private CourseService courseService;
    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private AssignmentService assignmentService;
    @Autowired
    private SubmissionService submissionService;
    @Autowired
    private QuizService quizService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private LessonProgressService lessonProgressService;

    @Test
    void schemaContainsAllEntityTablesJoinTableAndForeignKeys() throws Exception {
        Set<String> tables = new HashSet<>();
        Set<String> submissionForeignKeys = new HashSet<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (ResultSet rs = metaData.getTables(null, null, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    tables.add(rs.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
                }
            }
            try (ResultSet rs = metaData.getImportedKeys(null, null, "submissions")) {
                while (rs.next()) {
                    submissionForeignKeys.add(rs.getString("FKCOLUMN_NAME").toLowerCase(Locale.ROOT));
                }
            }
        }

        assertThat(tables).contains(
                "users", "profiles", "categories", "tags", "courses", "course_tag",
                "modules", "lessons", "lesson_progress", "assignments", "submissions",
                "quizzes", "questions", "answer_options", "quiz_submissions",
                "enrollments", "certificates", "course_reviews", "notifications");
        assertThat(submissionForeignKeys).contains("assignment_id", "student_id");
    }

    @Test
    void userProfileOneToOneIsCascadedAndLoaded() {
        UserResponse created = userService.create(new CreateUserRequest(
                "Profile Test", "profile.test@test.local", Role.STUDENT,
                "Short bio", "https://example.com/avatar.png", "+7 900 123-45-67"));
        Long userId = created.id();
        entityManager.flush();
        entityManager.clear();

        User loaded = userRepository.findById(userId).orElseThrow();
        assertThat(loaded.getProfile()).isNotNull();
        assertThat(loaded.getProfile().getBio()).isEqualTo("Short bio");
        assertThat(loaded.getProfile().getAvatarUrl()).isEqualTo("https://example.com/avatar.png");
        assertThat(profileRepository.findByUserId(userId))
                .get()
                .extracting(Profile::getPhone)
                .isEqualTo("+7 900 123-45-67");
        assertThat(created.profile()).isNotNull();
        assertThat(created.profile().phone()).isEqualTo("+7 900 123-45-67");
    }

    @Test
    void courseModulesAndLessonsArePersistedByCascadeAndOrphanRemovalDeletesLesson() {
        Fixture fixture = data.createCourseFixture();
        Category category = categoryRepository.findById(fixture.category().id()).orElseThrow();
        User teacher = userRepository.findById(fixture.teacher().id()).orElseThrow();

        Course course = new Course();
        course.setTitle("Cascade course");
        course.setDescription("Checks cascade PERSIST from Course to Module and Lesson");
        course.setCategory(category);
        course.setTeacher(teacher);
        course.setDurationHours(10);
        course.setPublished(true);

        Module module = new Module();
        module.setTitle("Cascade module");
        module.setOrderIndex(1);
        Lesson lesson = new Lesson();
        lesson.setTitle("Cascade lesson");
        lesson.setContent("Cascade lesson content");
        lesson.setOrderIndex(1);
        module.addLesson(lesson);
        course.addModule(module);

        Course saved = courseRepository.saveAndFlush(course);
        Long courseId = saved.getId();
        Long moduleId = module.getId();
        Long lessonId = lesson.getId();
        entityManager.clear();

        Course reloaded = courseRepository.findById(courseId).orElseThrow();
        assertThat(reloaded.getModules()).hasSize(1);
        assertThat(reloaded.getModules().getFirst().getLessons())
                .extracting(Lesson::getId)
                .containsExactly(lessonId);

        Module managedModule = moduleRepository.findById(moduleId).orElseThrow();
        Lesson managedLesson = lessonRepository.findById(lessonId).orElseThrow();
        managedModule.removeLesson(managedLesson);
        moduleRepository.saveAndFlush(managedModule);
        entityManager.clear();

        assertThat(lessonRepository.existsById(lessonId)).isFalse();
        assertThat(moduleRepository.existsById(moduleId)).isTrue();
    }

    @Test
    void uniqueEmailIsEnforcedByServiceAndByDatabaseConstraint() {
        UserResponse first = userService.create(new CreateUserRequest(
                "Unique One", "Unique.Email@Test.Local", Role.STUDENT, null, null, null));
        assertThat(first.email()).isEqualTo("unique.email@test.local");

        assertThatThrownBy(() -> userService.create(new CreateUserRequest(
                "Unique Two", "unique.email@test.local", Role.TEACHER, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже существует");

        User duplicate = new User();
        duplicate.setName("Direct Duplicate");
        duplicate.setEmail("unique.email@test.local");
        duplicate.setRole(Role.STUDENT);
        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enrollmentBusinessLogicPreventsDuplicates() {
        Fixture fixture = data.createCourseFixture();

        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThat(enrollment.status().name()).isEqualTo("ACTIVE");
        assertThat(enrollment.enrolledAt()).isNotNull();
        assertThat(enrollment.courseId()).isEqualTo(fixture.course().id());
        assertThat(enrollment.studentId()).isEqualTo(fixture.student().id());
        assertThat(enrollmentRepository.existsByStudentIdAndCourseId(fixture.student().id(), fixture.course().id()))
                .isTrue();

        assertThatThrownBy(() -> enrollmentService.enroll(fixture.course().id(), fixture.student().id()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже записан");
        assertThat(enrollmentRepository.findByCourseIdOrderByEnrolledAtAsc(fixture.course().id())).hasSize(1);
    }

    @Test
    void submissionIsUniquePerStudentAndAssignmentAndCascadesOnAssignmentDelete() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        SubmissionResponse submission = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("My solution"));
        Long submissionId = submission.id();
        assertThat(submission.status().name()).isEqualTo("SUBMITTED");
        assertThat(submission.score()).isNull();

        assertThatThrownBy(() -> submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Second attempt")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже отправил");

        assignmentService.delete(fixture.assignment().id());
        entityManager.flush();
        entityManager.clear();

        assertThat(assignmentRepository.existsById(fixture.assignment().id())).isFalse();
        assertThat(submissionRepository.existsById(submissionId)).isFalse();
    }

    @Test
    void deletingQuizCascadesQuestionsOptionsAndResultsButKeepsModule() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        QuizSubmissionResponse result = quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(TestDataFactory.correctAnswers(fixture.quiz())));
        entityManager.flush();
        entityManager.clear();

        List<Long> questionIds = fixture.quiz().questions().stream().map(q -> q.id()).toList();
        List<Long> optionIds = fixture.quiz().questions().stream()
                .flatMap(q -> q.options().stream())
                .map(o -> o.id())
                .toList();

        quizService.deleteQuiz(fixture.quiz().id());
        entityManager.flush();
        entityManager.clear();

        assertThat(quizRepository.existsById(fixture.quiz().id())).isFalse();
        assertThat(quizSubmissionRepository.existsById(result.id())).isFalse();
        for (Long questionId : questionIds) {
            assertThat(questionRepository.existsById(questionId)).isFalse();
        }
        for (Long optionId : optionIds) {
            assertThat(answerOptionRepository.existsById(optionId)).isFalse();
        }
        assertThat(moduleRepository.findById(fixture.module1().id()).orElseThrow().getQuiz()).isNull();
    }

    @Test
    void updateOperationsPersistChangesForUserCategoryCourseAndTag() {
        Fixture fixture = data.createCourseFixture();
        TagResponse customTag = tagService.create(new TagRequest("custom-tag-update"));

        userService.update(fixture.student().id(), new UpdateUserRequest(
                "Updated Student", "updated.student@test.local", Role.STUDENT,
                "Updated bio", "https://example.com/new-avatar.png", "+7 111 222-33-44"));
        categoryService.update(fixture.category().id(), new CategoryRequest(
                "Updated Category", "Updated category description"));
        CourseResponse updatedCourse = courseService.update(fixture.course().id(), new CourseRequest(
                "Updated Course Title",
                "Updated course description",
                fixture.category().id(),
                fixture.teacher().id(),
                42,
                fixture.course().startDate().plusDays(5),
                false,
                Set.of("Java", customTag.name())));
        tagService.update(customTag.id(), new TagRequest("custom-tag-renamed"));
        entityManager.flush();
        entityManager.clear();

        User loadedUser = userRepository.findById(fixture.student().id()).orElseThrow();
        assertThat(loadedUser.getName()).isEqualTo("Updated Student");
        assertThat(loadedUser.getEmail()).isEqualTo("updated.student@test.local");
        assertThat(loadedUser.getProfile().getBio()).isEqualTo("Updated bio");

        assertThat(categoryRepository.findById(fixture.category().id()).orElseThrow().getName())
                .isEqualTo("Updated Category");

        Course loadedCourse = courseRepository.findById(fixture.course().id()).orElseThrow();
        assertThat(loadedCourse.getTitle()).isEqualTo("Updated Course Title");
        assertThat(loadedCourse.getDurationHours()).isEqualTo(42);
        assertThat(loadedCourse.isPublished()).isFalse();
        assertThat(loadedCourse.getTags()).extracting("name").containsExactlyInAnyOrder("Java", "custom-tag-renamed");
        assertThat(updatedCourse.title()).isEqualTo("Updated Course Title");
    }

    @Test
    void deletingCourseCascadesFullAggregateAndKeepsUsersAndCatalog() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse firstEnrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        EnrollmentResponse secondEnrollment = enrollmentService.enroll(fixture.course().id(), fixture.secondStudent().id());

        SubmissionResponse submission = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Solution to be cascaded"));
        submissionService.grade(submission.id(), new GradeRequest(75, "Good"));
        QuizSubmissionResponse quizResult = quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(TestDataFactory.correctAnswers(fixture.quiz())));
        lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.student().id());
        EnrollmentResponse completed = enrollmentService.complete(secondEnrollment.id());
        Long certificateId = completed.certificate().id();
        reviewService.addReview(fixture.course().id(), fixture.secondStudent().id(),
                new ReviewRequest(5, "Great course"));
        entityManager.flush();
        entityManager.clear();

        courseService.delete(fixture.course().id());
        entityManager.flush();
        entityManager.clear();

        assertThat(courseRepository.existsById(fixture.course().id())).isFalse();
        assertThat(moduleRepository.existsById(fixture.module1().id())).isFalse();
        assertThat(moduleRepository.existsById(fixture.module2().id())).isFalse();
        assertThat(lessonRepository.existsById(fixture.lesson1().id())).isFalse();
        assertThat(lessonRepository.existsById(fixture.lesson2().id())).isFalse();
        assertThat(assignmentRepository.existsById(fixture.assignment().id())).isFalse();
        assertThat(submissionRepository.existsById(submission.id())).isFalse();
        assertThat(quizRepository.existsById(fixture.quiz().id())).isFalse();
        assertThat(quizSubmissionRepository.existsById(quizResult.id())).isFalse();
        assertThat(enrollmentRepository.existsById(firstEnrollment.id())).isFalse();
        assertThat(enrollmentRepository.existsById(secondEnrollment.id())).isFalse();
        assertThat(certificateRepository.existsById(certificateId)).isFalse();
        assertThat(courseReviewRepository.findByCourseIdOrderByCreatedAtDesc(fixture.course().id())).isEmpty();
        assertThat(lessonProgressRepository.findByStudentIdOrderByIdAsc(fixture.student().id())).isEmpty();

        assertThat(userRepository.existsById(fixture.teacher().id())).isTrue();
        assertThat(userRepository.existsById(fixture.student().id())).isTrue();
        assertThat(userRepository.existsById(fixture.secondStudent().id())).isTrue();
        assertThat(categoryRepository.existsById(fixture.category().id())).isTrue();
    }

    @Test
    void deletingStudentRemovesDependentLearningDataButKeepsCourseAndTeacher() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        SubmissionResponse submission = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Student solution"));
        QuizSubmissionResponse quizResult = quizService.takeQuiz(fixture.quiz().id(), fixture.student().id(),
                new TakeQuizRequest(TestDataFactory.correctAnswers(fixture.quiz())));
        lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.student().id());
        EnrollmentResponse completed = enrollmentService.complete(enrollment.id());
        reviewService.addReview(fixture.course().id(), fixture.student().id(), new ReviewRequest(4, "Nice"));
        Long studentId = fixture.student().id();
        entityManager.flush();
        entityManager.clear();

        userService.delete(studentId);
        entityManager.flush();
        entityManager.clear();

        assertThat(userRepository.existsById(studentId)).isFalse();
        assertThat(profileRepository.findByUserId(studentId)).isEmpty();
        assertThat(submissionRepository.existsById(submission.id())).isFalse();
        assertThat(quizSubmissionRepository.existsById(quizResult.id())).isFalse();
        assertThat(lessonProgressRepository.findByStudentIdOrderByIdAsc(studentId)).isEmpty();
        assertThat(enrollmentRepository.findById(enrollment.id())).isEmpty();
        assertThat(certificateRepository.findById(completed.certificate().id())).isEmpty();
        assertThat(notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(studentId)).isEmpty();

        assertThat(courseRepository.existsById(fixture.course().id())).isTrue();
        assertThat(userRepository.existsById(fixture.teacher().id())).isTrue();
        assertThat(quizRepository.existsById(fixture.quiz().id())).isTrue();
    }

    @Test
    void teacherWithCoursesCannotBeDeleted() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> userService.delete(fixture.teacher().id()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("преподавателем");
        assertThat(userRepository.existsById(fixture.teacher().id())).isTrue();
    }

    @Test
    void categoryWithCoursesCannotBeDeletedButCanBeDeletedAfterCourseRemoval() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> categoryService.delete(fixture.category().id()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("привязаны курсы");

        courseService.delete(fixture.course().id());
        categoryService.delete(fixture.category().id());
        entityManager.flush();
        entityManager.clear();

        assertThat(categoryRepository.existsById(fixture.category().id())).isFalse();
    }

    @Test
    void deletingTagDetachesItFromCourseOnOwningSide() {
        Fixture fixture = data.createCourseFixture();
        String tagName = "detach-" + System.nanoTime();
        TagResponse tag = tagService.create(new TagRequest(tagName));
        courseService.update(fixture.course().id(), new CourseRequest(
                fixture.course().title(), fixture.course().description(), fixture.category().id(),
                fixture.teacher().id(), fixture.course().durationHours(), fixture.course().startDate(),
                fixture.course().published(), Set.of(tagName)));

        tagService.delete(tag.id());
        entityManager.flush();
        entityManager.clear();

        assertThat(tagRepository.existsById(tag.id())).isFalse();
        assertThat(courseRepository.findById(fixture.course().id()).orElseThrow().getTags())
                .extracting("name")
                .doesNotContain(tagName);
    }

    @Test
    void standaloneAssignmentCrudAndListingWork() {
        Fixture fixture = data.createCourseFixture();

        var updated = assignmentService.update(fixture.assignment().id(), new AssignmentRequest(
                "Updated homework", "Updated description", Instant.now().plus(9, ChronoUnit.DAYS), 80));
        assertThat(updated.title()).isEqualTo("Updated homework");
        assertThat(updated.maxScore()).isEqualTo(80);

        assertThat(assignmentService.list(fixture.lesson2().id(), null)).hasSize(1);
        assertThat(assignmentService.list(null, fixture.course().id())).hasSize(1);

        assignmentService.delete(fixture.assignment().id());
        entityManager.flush();
        entityManager.clear();
        assertThat(assignmentRepository.findById(fixture.assignment().id())).isEmpty();
    }
}
