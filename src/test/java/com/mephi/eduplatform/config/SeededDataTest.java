package com.mephi.eduplatform.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mephi.eduplatform.repository.CategoryRepository;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:edu_platform_seed;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "app.seed-data=true"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SeededDataTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    private JsonNode getJson(String url, Object... uriVars) throws Exception {
        MvcResult result = mockMvc.perform(get(url, uriVars))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static Long idByEmail(JsonNode users, String email) {
        return StreamSupport.stream(users.spliterator(), false)
                .filter(user -> email.equals(user.get("email").asText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("User not found: " + email))
                .get("id").asLong();
    }

    private static Long idByTitleContaining(JsonNode items, String fragment) {
        return StreamSupport.stream(items.spliterator(), false)
                .filter(item -> item.get("title").asText().contains(fragment))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Item not found: " + fragment))
                .get("id").asLong();
    }

    @Test
    void seederCreatesReferentialDemoDataset() {
        assertThat(userRepository.count()).isEqualTo(6);
        assertThat(categoryRepository.count()).isEqualTo(3);
        assertThat(courseRepository.count()).isEqualTo(2);

        assertThat(enrollmentRepository.count()).isEqualTo(4);
    }

    @Test
    void seededUsersAndCatalogAreExposedThroughRest() throws Exception {
        JsonNode users = getJson("/api/users");
        assertThat(users).hasSize(6);
        List<String> emails = StreamSupport.stream(users.spliterator(), false)
                .map(user -> user.get("email").asText())
                .toList();
        assertThat(emails).containsExactlyInAnyOrder(
                "admin@edu.local",
                "ivan.petrov@edu.local",
                "anna.smirnova@edu.local",
                "alexey.sokolov@edu.local",
                "maria.kuznetsova@edu.local",
                "dmitry.volkov@edu.local");

        assertThat(StreamSupport.stream(users.spliterator(), false)
                .filter(user -> user.hasNonNull("profile")))
                .hasSize(6);

        mockMvc.perform(get("/api/users").param("role", "TEACHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/users").param("role", "STUDENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        JsonNode categories = getJson("/api/categories");
        assertThat(categories).hasSize(3);

        JsonNode courses = getJson("/api/courses");
        assertThat(courses).hasSize(2);
        Long hibernateId = idByTitleContaining(courses, "Hibernate");
        Long restId = idByTitleContaining(courses, "Spring Boot");

        JsonNode hibernate = getJson("/api/courses/{id}", hibernateId);
        assertThat(hibernate.get("modules")).hasSize(2);
        assertThat(hibernate.get("modules").get(0).get("lessons")).hasSize(2);
        assertThat(hibernate.get("modules").get(1).get("lessons")).hasSize(2);
        assertThat(hibernate.get("modules").get(0).get("quiz").get("questionsCount").asInt()).isEqualTo(3);
        assertThat(hibernate.get("modules").get(1).path("quiz").isMissingNode()
                || hibernate.get("modules").get(1).path("quiz").isNull()).isTrue();
        assertThat(StreamSupport.stream(hibernate.get("tags").spliterator(), false)
                .map(JsonNode::asText).toList())
                .contains("Java", "Hibernate", "JPA", "PostgreSQL");
        assertThat(hibernate.get("teacherName").asText()).isNotBlank();
        assertThat(hibernate.get("categoryName").asText()).isNotBlank();

        JsonNode rest = getJson("/api/courses/{id}", restId);
        assertThat(rest.get("modules")).hasSize(1);
        assertThat(rest.get("modules").get(0).get("lessons").get(0).get("assignments")).hasSize(1);
        assertThat(rest.get("modules").get(0).get("quiz").get("questionsCount").asInt()).isEqualTo(1);
        assertThat(StreamSupport.stream(rest.get("tags").spliterator(), false)
                .map(JsonNode::asText).toList())
                .contains("Spring", "REST", "Docker");

        JsonNode byTag = getJson("/api/courses?tag=Hibernate");
        assertThat(byTag).hasSize(1);
        assertThat(byTag.get(0).get("id").asLong()).isEqualTo(hibernateId);
        assertThat(getJson("/api/courses?search=Hibernate")).hasSize(1);
        assertThat(getJson("/api/courses/{id}/modules", hibernateId)).hasSize(2);
    }

    @Test
    void seededStudentsHaveRealisticLearningHistory() throws Exception {
        JsonNode users = getJson("/api/users");
        long alexeyId = idByEmail(users, "alexey.sokolov@edu.local");
        long mariaId = idByEmail(users, "maria.kuznetsova@edu.local");
        long dmitryId = idByEmail(users, "dmitry.volkov@edu.local");
        long ivanId = idByEmail(users, "ivan.petrov@edu.local");

        JsonNode alexeyEnrollments = getJson("/api/users/{id}/enrollments", alexeyId);
        assertThat(alexeyEnrollments).hasSize(1);
        assertThat(alexeyEnrollments.get(0).get("status").asText()).isEqualTo("ACTIVE");
        assertThat(alexeyEnrollments.get(0).path("certificate").isMissingNode()
                || alexeyEnrollments.get(0).path("certificate").isNull()).isTrue();

        JsonNode alexeySubmissions = getJson("/api/users/{id}/submissions", alexeyId);
        assertThat(alexeySubmissions).hasSize(1);
        assertThat(alexeySubmissions.get(0).get("status").asText()).isEqualTo("GRADED");
        assertThat(alexeySubmissions.get(0).get("score").asInt()).isEqualTo(92);
        assertThat(alexeySubmissions.get(0).get("feedback").asText()).isNotBlank();
        assertThat(alexeySubmissions.get(0).get("gradedAt").isNull()).isFalse();

        JsonNode alexeyQuizzes = getJson("/api/users/{id}/quiz-results", alexeyId);
        assertThat(alexeyQuizzes).hasSize(1);
        assertThat(alexeyQuizzes.get(0).get("score").asInt()).isEqualTo(40);
        assertThat(alexeyQuizzes.get(0).get("maxScore").asInt()).isEqualTo(40);
        assertThat(alexeyQuizzes.get(0).get("percentage").asDouble()).isEqualTo(100.0);
        assertThat(alexeyQuizzes.get(0).get("passed").asBoolean()).isTrue();

        JsonNode alexeyProgress = getJson("/api/users/{id}/progress", alexeyId);
        assertThat(alexeyProgress).hasSize(1);
        assertThat(alexeyProgress.get(0).get("completed").asBoolean()).isTrue();
        assertThat(alexeyProgress.get(0).get("completedAt").isNull()).isFalse();

        JsonNode mariaEnrollments = getJson("/api/users/{id}/enrollments", mariaId);
        assertThat(mariaEnrollments).hasSize(1);
        assertThat(mariaEnrollments.get(0).get("status").asText()).isEqualTo("COMPLETED");
        assertThat(mariaEnrollments.get(0).get("completedAt").isNull()).isFalse();
        JsonNode certificate = mariaEnrollments.get(0).get("certificate");
        assertThat(certificate.get("certificateNumber").asText()).startsWith("CERT-");
        assertThat(certificate.get("issuedAt").isNull()).isFalse();
        long enrollmentId = mariaEnrollments.get(0).get("id").asLong();

        JsonNode mariaCertificates = getJson("/api/users/{id}/certificates", mariaId);
        assertThat(mariaCertificates).hasSize(1);
        assertThat(mariaCertificates.get(0).get("enrollmentId").asLong()).isEqualTo(enrollmentId);
        mockMvc.perform(get("/api/enrollments/{id}/certificate", enrollmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificateNumber").value(certificate.get("certificateNumber").asText()));

        JsonNode mariaReviews = getJson("/api/users/{id}/reviews", mariaId);
        assertThat(mariaReviews).hasSize(1);
        assertThat(mariaReviews.get(0).get("rating").asInt()).isEqualTo(5);
        assertThat(mariaReviews.get(0).get("comment").asText()).isNotBlank();
        long courseId = mariaReviews.get(0).get("courseId").asLong();
        assertThat(getJson("/api/courses/{id}/reviews", courseId)).hasSize(1);

        JsonNode mariaSubmissions = getJson("/api/users/{id}/submissions", mariaId);
        assertThat(mariaSubmissions).hasSize(1);
        assertThat(mariaSubmissions.get(0).get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(mariaSubmissions.get(0).path("score").isMissingNode()
                || mariaSubmissions.get(0).path("score").isNull()).isTrue();

        mockMvc.perform(get("/api/assignments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/assignments").param("courseId", String.valueOf(courseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        assertThat(getJson("/api/users/{id}/enrollments", dmitryId)).hasSize(2);
        JsonNode dmitryQuizzes = getJson("/api/users/{id}/quiz-results", dmitryId);
        assertThat(dmitryQuizzes).hasSize(1);
        assertThat(dmitryQuizzes.get(0).get("passed").asBoolean()).isTrue();
        assertThat(dmitryQuizzes.get(0).get("percentage").asDouble()).isEqualTo(100.0);

        long quizId = alexeyQuizzes.get(0).get("quizId").asLong();
        mockMvc.perform(get("/api/quizzes/{id}", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions.length()").value(3))
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist());
        mockMvc.perform(get("/api/quizzes/{id}/manage", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true));
        mockMvc.perform(get("/api/quizzes/{id}/results", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        JsonNode alexeyNotifications = getJson("/api/users/{id}/notifications", alexeyId);
        assertThat(alexeyNotifications).isNotEmpty();
        List<String> alexeyTypes = StreamSupport.stream(alexeyNotifications.spliterator(), false)
                .map(n -> n.get("type").asText()).toList();
        assertThat(alexeyTypes).contains("SUBMISSION_GRADED", "QUIZ_RESULT");
        assertThat(StreamSupport.stream(alexeyNotifications.spliterator(), false)
                .noneMatch(n -> n.get("read").asBoolean())).isTrue();

        JsonNode ivanNotifications = getJson("/api/users/{id}/notifications", ivanId);
        List<String> ivanTypes = StreamSupport.stream(ivanNotifications.spliterator(), false)
                .map(n -> n.get("type").asText()).toList();
        assertThat(ivanTypes).contains("SUBMISSION_RECEIVED", "REVIEW_RECEIVED");
    }

    @Test
    void seederSkipsSecondRunAndKeepsDataIntact() {
        long usersBefore = userRepository.count();
        long coursesBefore = courseRepository.count();
        long enrollmentsBefore = enrollmentRepository.count();

        seeder.run();
        seeder.run();

        assertThat(userRepository.count()).isEqualTo(usersBefore);
        assertThat(courseRepository.count()).isEqualTo(coursesBefore);
        assertThat(enrollmentRepository.count()).isEqualTo(enrollmentsBefore);
        assertThat(categoryRepository.count()).isEqualTo(3);
    }

    @Test
    void openApiActuatorAndErrorHandlingAreAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").exists())
                .andExpect(jsonPath("$.paths['/api/courses']").exists())
                .andExpect(jsonPath("$.paths['/api/courses/{courseId}/enroll']").exists())
                .andExpect(jsonPath("$.paths['/api/quizzes/{id}/take']").exists())
                .andExpect(jsonPath("$.paths['/api/notifications/{id}/read']").exists())
                .andExpect(jsonPath("$.components.schemas").exists());

        int swaggerStatus = mockMvc.perform(get("/swagger-ui/index.html"))
                .andReturn().getResponse().getStatus();
        assertThat(swaggerStatus).isIn(200, 302);

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/courses/{id}", 999_999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/courses/999999"));
    }
}
