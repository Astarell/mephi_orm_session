package com.mephi.eduplatform.web;

import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.LessonProgressResponse;
import com.mephi.eduplatform.dto.QuizDtos.QuizSubmissionResponse;
import com.mephi.eduplatform.dto.ReviewDtos.NotificationResponse;
import com.mephi.eduplatform.dto.ReviewDtos.ReviewResponse;
import com.mephi.eduplatform.service.CertificateService;
import com.mephi.eduplatform.service.EnrollmentService;
import com.mephi.eduplatform.service.LessonProgressService;
import com.mephi.eduplatform.service.NotificationService;
import com.mephi.eduplatform.service.QuizService;
import com.mephi.eduplatform.service.ReviewService;
import com.mephi.eduplatform.service.SubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "User activity", description = "Учебная активность пользователя: курсы, решения, тесты, отзывы, уведомления")
@RestController
@RequestMapping("/api/users/{userId}")
@RequiredArgsConstructor
public class UserActivityController {

    private final EnrollmentService enrollmentService;
    private final SubmissionService submissionService;
    private final QuizService quizService;
    private final NotificationService notificationService;
    private final CertificateService certificateService;
    private final LessonProgressService lessonProgressService;
    private final ReviewService reviewService;

    @Operation(summary = "Курсы, на которые записан пользователь")
    @GetMapping("/enrollments")
    public List<EnrollmentResponse> enrollments(@PathVariable Long userId) {
        return enrollmentService.listByStudent(userId);
    }

    @Operation(summary = "Решения заданий пользователя")
    @GetMapping("/submissions")
    public List<SubmissionResponse> submissions(@PathVariable Long userId) {
        return submissionService.list(null, userId);
    }

    @Operation(summary = "Результаты тестов пользователя")
    @GetMapping("/quiz-results")
    public List<QuizSubmissionResponse> quizResults(@PathVariable Long userId) {
        return quizService.listResultsByStudent(userId);
    }

    @Operation(summary = "Уведомления пользователя")
    @GetMapping("/notifications")
    public List<NotificationResponse> notifications(@PathVariable Long userId) {
        return notificationService.listByUser(userId);
    }

    @Operation(summary = "Отметить все уведомления пользователя прочитанными")
    @PatchMapping("/notifications/read-all")
    public Map<String, Integer> markAllNotificationsRead(@PathVariable Long userId) {
        return Map.of("updated", notificationService.markAllRead(userId));
    }

    @Operation(summary = "Сертификаты пользователя")
    @GetMapping("/certificates")
    public List<CertificateResponse> certificates(@PathVariable Long userId) {
        return certificateService.listByStudent(userId);
    }

    @Operation(summary = "Прогресс по урокам (опционально фильтр по courseId)")
    @GetMapping("/progress")
    public List<LessonProgressResponse> progress(@PathVariable Long userId,
                                                 @RequestParam(required = false) Long courseId) {
        return lessonProgressService.listByStudent(userId, courseId);
    }

    @Operation(summary = "Отзывы, оставленные пользователем")
    @GetMapping("/reviews")
    public List<ReviewResponse> reviews(@PathVariable Long userId) {
        return reviewService.listByStudent(userId);
    }
}
