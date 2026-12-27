package com.mephi.eduplatform.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.QuizDtos.OptionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuestionRequest;
import com.mephi.eduplatform.dto.QuizDtos.QuizRequest;
import com.mephi.eduplatform.dto.QuizDtos.TakeQuizRequest;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewRequest;
import com.mephi.eduplatform.entity.enums.QuestionType;
import com.mephi.eduplatform.service.EnrollmentService;
import com.mephi.eduplatform.service.LessonProgressService;
import com.mephi.eduplatform.service.QuizService;
import com.mephi.eduplatform.service.ReviewService;
import com.mephi.eduplatform.service.SubmissionService;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class RestLearningApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private SubmissionService submissionService;
    @Autowired
    private QuizService quizService;
    @Autowired
    private LessonProgressService lessonProgressService;
    @Autowired
    private ReviewService reviewService;

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private long enrollViaRest(long courseId, long studentId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/courses/{courseId}/enroll", courseId)
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isCreated())
                .andReturn();
        return readJson(result).get("id").asLong();
    }

    @Test
    void assignmentSubmissionAndLessonCompletionEndpoints() throws Exception {
        Fixture fixture = data.createCourseFixture();
        long courseId = fixture.course().id();
        long studentId = fixture.student().id();
        long lessonId = fixture.lesson1().id();
        enrollViaRest(courseId, studentId);

        Map<String, Object> assignmentBody = new LinkedHashMap<>();
        assignmentBody.put("title", "REST assignment");
        assignmentBody.put("description", "Solve the REST assignment");
        assignmentBody.put("dueDate", Instant.now().plus(5, ChronoUnit.DAYS).toString());
        assignmentBody.put("maxScore", 50);
        MvcResult assignmentResult = mockMvc.perform(post("/api/lessons/{lessonId}/assignments", lessonId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(assignmentBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lessonId").value(lessonId))
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.title").value("REST assignment"))
                .andExpect(jsonPath("$.maxScore").value(50))
                .andExpect(jsonPath("$.submissionsCount").value(0))
                .andReturn();
        long assignmentId = readJson(assignmentResult).get("id").asLong();

        mockMvc.perform(get("/api/assignments/{id}", assignmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST assignment"));
        mockMvc.perform(get("/api/assignments").param("lessonId", String.valueOf(lessonId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) assignmentId)));
        mockMvc.perform(get("/api/assignments").param("courseId", String.valueOf(courseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) assignmentId)))
                .andExpect(jsonPath("$[*].id", hasItem(fixture.assignment().id().intValue())));
        mockMvc.perform(get("/api/assignments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) assignmentId)));
        mockMvc.perform(get("/api/assignments/{id}", 999_999L))
                .andExpect(status().isNotFound());

        Map<String, Object> updatedAssignment = new LinkedHashMap<>(assignmentBody);
        updatedAssignment.put("title", "Updated REST assignment");
        updatedAssignment.put("maxScore", 60);
        mockMvc.perform(put("/api/assignments/{id}", assignmentId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(updatedAssignment)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated REST assignment"))
                .andExpect(jsonPath("$.maxScore").value(60));
        mockMvc.perform(post("/api/lessons/{lessonId}/assignments", lessonId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Invalid", "description", "Missing fields"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dueDate").exists())
                .andExpect(jsonPath("$.fieldErrors.maxScore").exists());

        MvcResult submissionResult = mockMvc.perform(post("/api/assignments/{id}/submit", assignmentId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("My REST solution"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignmentId").value(assignmentId))
                .andExpect(jsonPath("$.studentId").value(studentId))
                .andExpect(jsonPath("$.content").value("My REST solution"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.score").doesNotExist())
                .andReturn();
        long submissionId = readJson(submissionResult).get("id").asLong();

        mockMvc.perform(post("/api/assignments/{id}/submit", assignmentId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("Second attempt"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mockMvc.perform(post("/api/assignments/{id}/submit", assignmentId)
                        .param("studentId", String.valueOf(fixture.teacher().id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("Teacher attempt"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/assignments/{id}/submit", assignmentId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.content").exists());
        mockMvc.perform(post("/api/assignments/{id}/submit", 999_999L)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("No assignment"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/assignments/{id}/submissions", assignmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(submissionId));
        mockMvc.perform(get("/api/assignments/{id}", assignmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissionsCount").value(1));

        mockMvc.perform(get("/api/submissions/{id}", submissionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value(fixture.student().name()));
        mockMvc.perform(get("/api/submissions/{id}", 999_999L))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/submissions/{id}", submissionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("Edited REST solution"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Edited REST solution"));

        mockMvc.perform(post("/api/submissions/{id}/grade", submissionId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(new GradeRequest(61, "Too high"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(post("/api/submissions/{id}/grade", submissionId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.score").exists());
        mockMvc.perform(post("/api/submissions/{id}/grade", submissionId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(new GradeRequest(59, "Great job"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.score").value(59))
                .andExpect(jsonPath("$.feedback").value("Great job"))
                .andExpect(jsonPath("$.gradedAt").value(notNullValue()));
        mockMvc.perform(put("/api/submissions/{id}", submissionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new SubmissionRequest("After grading"))))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/submissions/{id}/grade", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON).content(json(new GradeRequest(1, "No submission"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/submissions")
                        .param("assignmentId", String.valueOf(assignmentId))
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(submissionId));
        mockMvc.perform(get("/api/submissions").param("studentId", String.valueOf(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) submissionId)));
        mockMvc.perform(get("/api/submissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) submissionId)));

        MvcResult progressResult = mockMvc.perform(post("/api/lessons/{lessonId}/complete", fixture.lesson2().id())
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(fixture.lesson2().id()))
                .andExpect(jsonPath("$.completed").value(true))
                .andReturn();
        String completedAt = readJson(progressResult).get("completedAt").asText();
        mockMvc.perform(post("/api/lessons/{lessonId}/complete", fixture.lesson2().id())
                        .param("studentId", String.valueOf(studentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value(completedAt));

        mockMvc.perform(delete("/api/submissions/{id}", submissionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/submissions/{id}", submissionId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/assignments/{id}", assignmentId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/assignments/{id}", assignmentId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/assignments/{id}", assignmentId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/lessons/{id}", fixture.lesson2().id()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/assignments/{id}", fixture.assignment().id()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/lessons/{id}", fixture.lesson2().id()))
                .andExpect(status().isNotFound());
    }

    @Test
    void quizQuestionAndResultEndpoints() throws Exception {
        Fixture fixture = data.createCourseFixture();
        long courseId = fixture.course().id();
        long studentId = fixture.student().id();
        long quizId = fixture.quiz().id();
        enrollViaRest(courseId, studentId);

        mockMvc.perform(get("/api/quizzes/{id}", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(quizId))
                .andExpect(jsonPath("$.moduleId").value(fixture.module1().id()))
                .andExpect(jsonPath("$.courseId").value(courseId))
                .andExpect(jsonPath("$.title").value("Sample quiz"))
                .andExpect(jsonPath("$.questions", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].options", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correct").doesNotExist());
        mockMvc.perform(get("/api/quizzes/{id}/manage", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].options[0].correct").value(true))
                .andExpect(jsonPath("$.questions[0].options[1].correct").value(false))
                .andExpect(jsonPath("$.questions[1].options[0].correct").value(true))
                .andExpect(jsonPath("$.questions[1].options[1].correct").value(true));
        mockMvc.perform(get("/api/quizzes/{id}", 999_999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/quizzes/{id}", quizId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "REST updated quiz", "timeLimitMinutes", 20,
                                "passingScorePercentage", 65))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("REST updated quiz"))
                .andExpect(jsonPath("$.timeLimitMinutes").value(20))
                .andExpect(jsonPath("$.passingScorePercentage").value(65));
        mockMvc.perform(put("/api/quizzes/{id}", quizId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Invalid", "timeLimitMinutes", 20,
                                "passingScorePercentage", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.passingScorePercentage").exists());

        QuestionRequest thirdQuestion = new QuestionRequest(
                "Third REST question?", QuestionType.SINGLE_CHOICE, 5,
                List.of(new OptionRequest("Yes", true), new OptionRequest("No", false)));
        MvcResult addedQuestion = mockMvc.perform(post("/api/quizzes/{id}/questions", quizId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(thirdQuestion)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Third REST question?"))
                .andExpect(jsonPath("$.orderIndex").value(3))
                .andExpect(jsonPath("$.options", hasSize(2)))
                .andReturn();
        long addedQuestionId = readJson(addedQuestion).get("id").asLong();

        QuestionRequest invalidQuestion = new QuestionRequest(
                "Invalid single choice?", QuestionType.SINGLE_CHOICE, 5,
                List.of(new OptionRequest("A", true), new OptionRequest("B", true)));
        mockMvc.perform(post("/api/quizzes/{id}/questions", quizId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(invalidQuestion)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(post("/api/quizzes/{id}/questions", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON).content(json(thirdQuestion)))
                .andExpect(status().isNotFound());

        QuestionRequest replacedQuestion = new QuestionRequest(
                "Third question replaced", QuestionType.MULTIPLE_CHOICE, 8,
                List.of(new OptionRequest("One", true), new OptionRequest("Two", true),
                        new OptionRequest("Three", false)));
        mockMvc.perform(put("/api/questions/{id}", addedQuestionId)
                        .contentType(MediaType.APPLICATION_JSON).content(json(replacedQuestion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("Third question replaced"))
                .andExpect(jsonPath("$.type").value("MULTIPLE_CHOICE"))
                .andExpect(jsonPath("$.points").value(8))
                .andExpect(jsonPath("$.options", hasSize(3)));
        mockMvc.perform(put("/api/questions/{id}", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON).content(json(replacedQuestion)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/questions/{id}", addedQuestionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/quizzes/{id}/manage", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(2)));

        Map<Long, List<Long>> perfect = TestDataFactory.correctAnswers(fixture.quiz());
        MvcResult perfectResult = mockMvc.perform(post("/api/quizzes/{id}/take", quizId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TakeQuizRequest(perfect))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quizId").value(quizId))
                .andExpect(jsonPath("$.studentId").value(studentId))
                .andExpect(jsonPath("$.score").value(30))
                .andExpect(jsonPath("$.maxScore").value(30))
                .andExpect(jsonPath("$.percentage").value(100.0))
                .andExpect(jsonPath("$.passed").value(true))
                .andReturn();
        long firstResultId = readJson(perfectResult).get("id").asLong();

        Map<Long, List<Long>> wrongAnswers = new LinkedHashMap<>();
        wrongAnswers.put(fixture.quiz().questions().getFirst().id(),
                List.of(TestDataFactory.firstWrongOptionId(fixture.quiz(), 0)));
        wrongAnswers.put(fixture.quiz().questions().get(1).id(),
                List.of(fixture.quiz().questions().get(1).options().stream()
                        .filter(option -> !option.correct()).findFirst().orElseThrow().id()));
        MvcResult failedResult = mockMvc.perform(post("/api/quizzes/{id}/take", quizId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TakeQuizRequest(wrongAnswers))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").value(0))
                .andExpect(jsonPath("$.maxScore").value(30))
                .andExpect(jsonPath("$.percentage").value(0.0))
                .andExpect(jsonPath("$.passed").value(false))
                .andReturn();
        long secondResultId = readJson(failedResult).get("id").asLong();

        mockMvc.perform(post("/api/quizzes/{id}/take", quizId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TakeQuizRequest(Map.of(999_999L, List.of(1L))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(post("/api/quizzes/{id}/take", quizId)
                        .param("studentId", String.valueOf(fixture.secondStudent().id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TakeQuizRequest(perfect))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/quizzes/{id}/take", quizId)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.answers").exists());
        mockMvc.perform(post("/api/quizzes/{id}/take", 999_999L)
                        .param("studentId", String.valueOf(studentId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new TakeQuizRequest(perfect))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/quizzes/{id}/results", quizId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", hasItem((int) firstResultId)))
                .andExpect(jsonPath("$[*].id", hasItem((int) secondResultId)));
        mockMvc.perform(get("/api/quizzes/{id}/results", 999_999L))
                .andExpect(status().isNotFound());

        long firstQuestionId = fixture.quiz().questions().getFirst().id();
        long lastQuestionId = fixture.quiz().questions().get(1).id();
        mockMvc.perform(delete("/api/questions/{id}", firstQuestionId))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/questions/{id}", lastQuestionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(delete("/api/quizzes/{id}", quizId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/quizzes/{id}", quizId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/modules/{moduleId}/quiz", fixture.module1().id()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/quizzes/{id}", quizId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/modules/{moduleId}/quiz", 999_999L))
                .andExpect(status().isNotFound());

        QuizRequest emptyQuiz = new QuizRequest("Empty quiz", 10, 50, List.of());
        mockMvc.perform(post("/api/modules/{moduleId}/quiz", fixture.module2().id())
                        .contentType(MediaType.APPLICATION_JSON).content(json(emptyQuiz)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.questions").exists());
        MvcResult newQuiz = mockMvc.perform(post("/api/modules/{moduleId}/quiz", fixture.module2().id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(TestDataFactory.sampleQuizRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.moduleId").value(fixture.module2().id()))
                .andReturn();
        long newQuizId = readJson(newQuiz).get("id").asLong();
        mockMvc.perform(get("/api/modules/{moduleId}/quiz", fixture.module2().id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newQuizId))
                .andExpect(jsonPath("$.questionsCount").doesNotExist())
                .andExpect(jsonPath("$.questions", hasSize(2)));
    }

    @Test
    void userActivityNotificationEndpointsAndCentralizedErrors() throws Exception {
        Fixture fixture = data.createCourseFixture();
        long courseId = fixture.course().id();
        long studentId = fixture.student().id();

        EnrollmentResponse enrollment = enrollmentService.enroll(courseId, studentId);
        lessonProgressService.completeLesson(fixture.lesson1().id(), studentId);
        var submission = submissionService.submit(fixture.assignment().id(), studentId,
                new SubmissionRequest("Activity solution"));
        submissionService.grade(submission.id(), new GradeRequest(88, "Good"));
        quizService.takeQuiz(fixture.quiz().id(), studentId,
                new TakeQuizRequest(TestDataFactory.correctAnswers(fixture.quiz())));
        reviewService.addReview(courseId, studentId, new ReviewRequest(5, "Activity review"));
        EnrollmentResponse completed = enrollmentService.complete(enrollment.id());
        long certificateId = completed.certificate().id();

        mockMvc.perform(get("/api/users/{userId}/enrollments", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("COMPLETED"));
        mockMvc.perform(get("/api/users/{userId}/submissions", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].score").value(88));
        mockMvc.perform(get("/api/users/{userId}/quiz-results", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].passed").value(true));
        mockMvc.perform(get("/api/users/{userId}/certificates", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(certificateId));
        mockMvc.perform(get("/api/users/{userId}/progress", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].lessonId").value(fixture.lesson1().id()))
                .andExpect(jsonPath("$[0].completed").value(true));
        mockMvc.perform(get("/api/users/{userId}/progress", studentId)
                        .param("courseId", String.valueOf(courseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/users/{userId}/reviews", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].rating").value(5));

        MvcResult notificationsResult = mockMvc.perform(get("/api/users/{userId}/notifications", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThan(3)))
                .andExpect(jsonPath("$[*].read", everyItem(is(false))))
                .andReturn();
        JsonNode notifications = readJson(notificationsResult);
        long notificationId = notifications.get(0).get("id").asLong();

        mockMvc.perform(patch("/api/notifications/{id}/read", notificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notificationId))
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(get("/api/notifications/{id}", notificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(get("/api/notifications/{id}", 999_999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/users/{userId}/notifications/read-all", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(notifications.size() - 1));
        mockMvc.perform(patch("/api/users/{userId}/notifications/read-all", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(0));
        mockMvc.perform(get("/api/users/{userId}/notifications", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].read", everyItem(is(true))));
        mockMvc.perform(patch("/api/users/{userId}/notifications/read-all", 999_999L))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/notifications/{id}", notificationId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/notifications/{id}", notificationId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/users/{userId}/enrollments", 999_999L)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/submissions", 999_999L)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/quiz-results", 999_999L)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/certificates", 999_999L)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/reviews", 999_999L)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/progress", 999_999L)).andExpect(status().isNotFound());

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content("{broken json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"email\":\"x@test.local\",\"role\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(get("/api/courses").param("categoryId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(delete("/api/enrollments/{id}", completed.id()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/enrollments/{id}", completed.id()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/certificates/{id}", certificateId))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/courses/{id}", courseId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/users/{userId}/submissions", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/users/{userId}/reviews", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/users/{userId}/progress", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/users/{userId}", studentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(fixture.student().email()));
    }
}
