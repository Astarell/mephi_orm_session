package com.mephi.eduplatform.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class RestApiIntegrationTest extends AbstractIntegrationTest {

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void userEndpointsSupportCrudValidationConflictsAndNotFound() throws Exception {
        String email = "rest.user." + System.nanoTime() + "@test.local";
        Map<String, Object> createBody = new LinkedHashMap<>();
        createBody.put("name", "REST Student");
        createBody.put("email", email.toUpperCase());
        createBody.put("role", "STUDENT");
        createBody.put("bio", "REST bio");
        createBody.put("avatarUrl", "https://example.com/avatar.png");
        createBody.put("phone", "+7 900 000-00-00");

        MvcResult createResult = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(createBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.name").value("REST Student"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.createdAt").value(notNullValue()))
                .andExpect(jsonPath("$.profile.bio").value("REST bio"))
                .andExpect(jsonPath("$.profile.phone").value("+7 900 000-00-00"))
                .andReturn();
        long userId = readJson(createResult).get("id").asLong();

        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(get("/api/users").param("role", "STUDENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].role", everyItem(is("STUDENT"))))
                .andExpect(jsonPath("$[*].email", hasItem(email)));
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email", hasItem(email)));

        String updatedEmail = "rest.user.updated." + System.nanoTime() + "@test.local";
        Map<String, Object> updateBody = new LinkedHashMap<>();
        updateBody.put("name", "REST Student Updated");
        updateBody.put("email", updatedEmail);
        updateBody.put("role", "TEACHER");
        updateBody.put("bio", "Updated bio");
        mockMvc.perform(put("/api/users/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("REST Student Updated"))
                .andExpect(jsonPath("$.email").value(updatedEmail))
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.profile.bio").value("Updated bio"));

        Map<String, Object> duplicateBody = new LinkedHashMap<>(updateBody);
        duplicateBody.put("email", updatedEmail);
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(duplicateBody)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/users"));

        Map<String, Object> secondUser = new LinkedHashMap<>(updateBody);
        secondUser.put("email", "rest.second." + System.nanoTime() + "@test.local");
        MvcResult secondResult = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(secondUser)))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = readJson(secondResult).get("id").asLong();
        mockMvc.perform(put("/api/users/{id}", secondId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        Map<String, Object> invalid = new LinkedHashMap<>();
        invalid.put("name", "   ");
        invalid.put("email", "not-an-email");
        invalid.put("role", null);
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.role").exists());

        mockMvc.perform(get("/api/users/{id}", 999_999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/users/999999"));
        mockMvc.perform(get("/api/users/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get("/api/users").param("role", "UNKNOWN_ROLE"))
                .andExpect(status().isBadRequest());

        Fixture fixture = data.createCourseFixture();
        mockMvc.perform(delete("/api/users/{id}", fixture.teacher().id()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(delete("/api/users/{id}", userId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/users/{id}", userId))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/users/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateBody)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/users").param("role", "TEACHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].email", hasItem(fixture.teacher().email())))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(hasItem((int) userId))));
    }

    @Test
    void categoryEndpointsSupportCrudValidationAndConflict() throws Exception {
        String name = "REST Category " + System.nanoTime();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "  " + name + "  ");
        body.put("description", "Category from REST");

        MvcResult created = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.description").value("Category from REST"))
                .andReturn();
        long categoryId = readJson(created).get("id").asLong();

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name.toLowerCase()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) categoryId)));
        mockMvc.perform(get("/api/categories/{id}", categoryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name));

        mockMvc.perform(put("/api/categories/{id}", categoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name + " updated", "description", "Updated"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name + " updated"))
                .andExpect(jsonPath("$.description").value("Updated"));

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        Fixture fixture = data.createCourseFixture();
        mockMvc.perform(delete("/api/categories/{id}", fixture.category().id()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(delete("/api/categories/{id}", categoryId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/categories/{id}", categoryId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/categories/{id}", 999_999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void tagEndpointsSupportCrudAndUniqueness() throws Exception {
        String name = "rest-tag-" + System.nanoTime();
        MvcResult created = mockMvc.perform(post("/api/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "  " + name + "  "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.name").value(name))
                .andReturn();
        long tagId = readJson(created).get("id").asLong();

        mockMvc.perform(post("/api/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name.toUpperCase()))))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) tagId)));
        mockMvc.perform(get("/api/tags/{id}", tagId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name));
        mockMvc.perform(put("/api/tags/{id}", tagId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name + "-renamed"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name + "-renamed"));
        mockMvc.perform(delete("/api/tags/{id}", tagId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/tags/{id}", tagId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tags/not-a-number"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void courseModulesLessonsEndpointsFollowFullLifecycle() throws Exception {
        Fixture fixture = data.createCourseFixture();

        mockMvc.perform(get("/api/courses/{id}", fixture.course().id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fixture.course().id()))
                .andExpect(jsonPath("$.categoryName").value(fixture.category().name()))
                .andExpect(jsonPath("$.teacherName").value(fixture.teacher().name()))
                .andExpect(jsonPath("$.tags", hasItem("Java")))
                .andExpect(jsonPath("$.modules", hasSize(2)))
                .andExpect(jsonPath("$.modules[0].lessons", hasSize(2)))
                .andExpect(jsonPath("$.modules[0].lessons[1].assignments[0].id")
                        .value(fixture.assignment().id()))
                .andExpect(jsonPath("$.modules[0].quiz.id").value(fixture.quiz().id()))
                .andExpect(jsonPath("$.modules[0].quiz.questionsCount").value(2))
                .andExpect(jsonPath("$.modules[1].quiz").doesNotExist());

        mockMvc.perform(get("/api/courses")
                        .param("categoryId", fixture.category().id().toString())
                        .param("teacherId", fixture.teacher().id().toString())
                        .param("tag", "java")
                        .param("search", fixture.course().title()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(fixture.course().id().intValue())));

        mockMvc.perform(get("/api/courses/{id}", 999_999L))
                .andExpect(status().isNotFound());

        CourseRequest invalidRole = new CourseRequest("Bad course", "Description",
                fixture.category().id(), fixture.student().id(), 10, LocalDate.now().plusDays(3),
                true, Set.of("Java"));
        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON).content(json(invalidRole)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        Map<String, Object> courseBody = new LinkedHashMap<>();
        courseBody.put("title", "REST Course");
        courseBody.put("description", "Created through REST");
        courseBody.put("categoryId", fixture.category().id());
        courseBody.put("teacherId", fixture.teacher().id());
        courseBody.put("durationHours", 12);
        courseBody.put("startDate", LocalDate.now().plusDays(10).toString());
        courseBody.put("published", true);
        courseBody.put("tags", List.of("Java", "REST-tag-" + System.nanoTime()));
        MvcResult courseResult = mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON).content(json(courseBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("REST Course"))
                .andExpect(jsonPath("$.modules", hasSize(0)))
                .andReturn();
        long courseId = readJson(courseResult).get("id").asLong();

        Map<String, Object> moduleBody = new LinkedHashMap<>();
        moduleBody.put("title", "REST Module");
        moduleBody.put("description", "Module from REST");
        moduleBody.put("orderIndex", 1);
        MvcResult moduleResult = mockMvc.perform(post("/api/courses/{courseId}/modules", courseId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(moduleBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.orderIndex").value(1))
                .andExpect(jsonPath("$.lessonCount").value(0))
                .andReturn();
        long moduleId = readJson(moduleResult).get("id").asLong();

        mockMvc.perform(get("/api/courses/{courseId}/modules", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(moduleId));
        mockMvc.perform(get("/api/modules/{id}", moduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST Module"));
        mockMvc.perform(put("/api/modules/{id}", moduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "REST Module Updated",
                                "description", "Updated", "orderIndex", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST Module Updated"))
                .andExpect(jsonPath("$.orderIndex").value(5));

        Map<String, Object> lessonBody = new LinkedHashMap<>();
        lessonBody.put("title", "REST Lesson");
        lessonBody.put("content", "Lesson content");
        lessonBody.put("videoUrl", "https://example.com/video");
        lessonBody.put("orderIndex", 1);
        MvcResult lessonResult = mockMvc.perform(post("/api/modules/{moduleId}/lessons", moduleId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(lessonBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.moduleId").value(moduleId))
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.assignmentsCount").value(0))
                .andReturn();
        long lessonId = readJson(lessonResult).get("id").asLong();

        mockMvc.perform(get("/api/modules/{moduleId}/lessons", moduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(lessonId));
        mockMvc.perform(get("/api/lessons/{id}", lessonId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST Lesson"));
        mockMvc.perform(put("/api/lessons/{id}", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "REST Lesson Updated",
                                "content", "Updated content", "orderIndex", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST Lesson Updated"));

        mockMvc.perform(post("/api/modules/{moduleId}/lessons", moduleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Duplicate", "content", "X", "orderIndex", 1))))
                .andExpect(status().isConflict());

        QuizRequest quizRequest = TestDataFactory.sampleQuizRequest();
        MvcResult quizResult = mockMvc.perform(post("/api/modules/{moduleId}/quiz", moduleId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(quizRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.moduleId").value(moduleId))
                .andExpect(jsonPath("$.questions", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true))
                .andReturn();
        long quizId = readJson(quizResult).get("id").asLong();

        mockMvc.perform(post("/api/modules/{moduleId}/quiz", moduleId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(quizRequest)))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/modules/{moduleId}/quiz", moduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(quizId))
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist());

        mockMvc.perform(delete("/api/lessons/{id}", lessonId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/lessons/{id}", lessonId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/modules/{moduleId}", moduleId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/quizzes/{id}", quizId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/courses/{id}", courseId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/courses/{id}", courseId))
                .andExpect(status().isNotFound());
    }

    @Test
    void enrollmentCertificateAndReviewEndpoints() throws Exception {
        Fixture fixture = data.createCourseFixture();
        long courseId = fixture.course().id();
        long studentId = fixture.student().id();

        MvcResult enrollResult = mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId)
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.studentId").value(studentId))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.certificate").doesNotExist())
                .andReturn();
        long enrollmentId = readJson(enrollResult).get("id").asLong();

        mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId)
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId)
                        .param("studentId", String.valueOf(fixture.teacher().id())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/courses/{courseId}/enrollments", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(enrollmentId));
        mockMvc.perform(get("/api/enrollments/{id}", enrollmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentEmail").value(fixture.student().email()));
        mockMvc.perform(get("/api/enrollments/{id}/certificate", enrollmentId))
                .andExpect(status().isNotFound());

        MvcResult completeResult = mockMvc.perform(post("/api/enrollments/{id}/complete", enrollmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").value(notNullValue()))
                .andExpect(jsonPath("$.certificate.certificateNumber").value(notNullValue()))
                .andReturn();
        JsonNode certificate = readJson(completeResult).get("certificate");
        long certificateId = certificate.get("id").asLong();
        String certificateNumber = certificate.get("certificateNumber").asText();

        mockMvc.perform(post("/api/enrollments/{id}/complete", enrollmentId))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/enrollments/{id}/certificate", enrollmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certificateNumber").value(certificateNumber));
        mockMvc.perform(get("/api/certificates/{id}", certificateId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrollmentId").value(enrollmentId));
        mockMvc.perform(get("/api/certificates/{id}", 999_999L))
                .andExpect(status().isNotFound());

        MvcResult reviewResult = mockMvc.perform(post("/api/courses/{courseId}/reviews", courseId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rating", 5, "comment", "Excellent course"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Excellent course"))
                .andReturn();
        long reviewId = readJson(reviewResult).get("id").asLong();

        mockMvc.perform(post("/api/courses/{courseId}/reviews", courseId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rating", 4, "comment", "Duplicate"))))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/courses/{courseId}/reviews", courseId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rating", 6, "comment", "Invalid rating"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.rating").exists());
        mockMvc.perform(get("/api/courses/{courseId}/reviews", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(reviewId));
        mockMvc.perform(get("/api/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseTitle").value(fixture.course().title()));
        mockMvc.perform(put("/api/reviews/{id}", reviewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rating", 4, "comment", "Updated review"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.comment").value("Updated review"));
        mockMvc.perform(delete("/api/reviews/{id}", reviewId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/reviews/{id}", reviewId))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/enrollments/{id}", enrollmentId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/enrollments/{id}", enrollmentId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/certificates/{id}", certificateId))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId)
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }
}
