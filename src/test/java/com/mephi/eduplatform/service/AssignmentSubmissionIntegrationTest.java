package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
import com.mephi.eduplatform.dto.ReviewDtos.NotificationResponse;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.entity.enums.SubmissionStatus;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.SubmissionRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class AssignmentSubmissionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private AssignmentService assignmentService;
    @Autowired
    private SubmissionService submissionService;
    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private SubmissionRepository submissionRepository;

    @Test
    void creatingAssignmentNotifiesOnlyEnrolledStudents() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        AssignmentResponse created = assignmentService.create(fixture.lesson1().id(), new AssignmentRequest(
                "New notification homework",
                "Read the materials and answer the questions",
                Instant.now().plus(5, ChronoUnit.DAYS),
                40));

        assertThat(created.submissionsCount()).isZero();
        assertThat(created.courseId()).isEqualTo(fixture.course().id());
        assertThat(created.lessonTitle()).isEqualTo(fixture.lesson1().title());

        List<NotificationResponse> studentNotifications = notificationService.listByUser(fixture.student().id());
        assertThat(studentNotifications)
                .filteredOn(n -> n.type() == NotificationType.ASSIGNMENT_CREATED)
                .singleElement()
                .satisfies(n -> {
                    assertThat(n.title()).isEqualTo("Новое задание в курсе");
                    assertThat(n.message()).contains("New notification homework");
                });
        assertThat(notificationService.listByUser(fixture.secondStudent().id())).isEmpty();
    }

    @Test
    void submissionFlowChecksEnrollmentRoleUniquenessGradingAndNotifications() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThatThrownBy(() -> submissionService.submit(fixture.assignment().id(), fixture.secondStudent().id(),
                new SubmissionRequest("Not enrolled")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не записан на курс");
        assertThatThrownBy(() -> submissionService.submit(fixture.assignment().id(), fixture.teacher().id(),
                new SubmissionRequest("Teacher cannot submit")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не является студентом");

        SubmissionResponse submitted = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Initial solution"));
        assertThat(submitted.status()).isEqualTo(SubmissionStatus.SUBMITTED);
        assertThat(submitted.score()).isNull();
        assertThat(submitted.assignmentId()).isEqualTo(fixture.assignment().id());
        assertThat(submitted.studentName()).isEqualTo(fixture.student().name());

        assertThatThrownBy(() -> submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Second solution")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Повторная отправка запрещена");

        SubmissionResponse edited = submissionService.updateContent(submitted.id(),
                new SubmissionRequest("Improved solution before grading"));
        assertThat(edited.content()).isEqualTo("Improved solution before grading");

        assertThatThrownBy(() -> submissionService.grade(submitted.id(), new GradeRequest(101, "Too high")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("превышает максимальный балл");

        SubmissionResponse graded = submissionService.grade(submitted.id(),
                new GradeRequest(95, "Excellent work"));
        assertThat(graded.status()).isEqualTo(SubmissionStatus.GRADED);
        assertThat(graded.score()).isEqualTo(95);
        assertThat(graded.feedback()).isEqualTo("Excellent work");
        assertThat(graded.gradedAt()).isNotNull();

        assertThatThrownBy(() -> submissionService.updateContent(submitted.id(), new SubmissionRequest("After grading")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже проверено");

        assertThat(assignmentService.get(fixture.assignment().id()).submissionsCount()).isEqualTo(1);
        assertThat(submissionService.list(fixture.assignment().id(), null))
                .extracting(SubmissionResponse::id)
                .containsExactly(submitted.id());
        assertThat(submissionService.list(null, fixture.student().id()))
                .extracting(SubmissionResponse::id)
                .containsExactly(submitted.id());
        assertThat(submissionService.list(null, null))
                .extracting(SubmissionResponse::id)
                .contains(submitted.id());

        assertThat(notificationService.listByUser(fixture.student().id()))
                .anyMatch(n -> n.type() == NotificationType.SUBMISSION_GRADED && n.message().contains("95 из 100"));
        assertThat(notificationService.listByUser(fixture.teacher().id()))
                .anyMatch(n -> n.type() == NotificationType.SUBMISSION_RECEIVED
                        && n.message().contains(fixture.student().name()));
    }

    @Test
    void assignmentMaxScoreCannotBeLoweredBelowAlreadyAwardedScore() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        SubmissionResponse submission = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("Solution"));
        submissionService.grade(submission.id(), new GradeRequest(90, "Good"));

        AssignmentRequest tooLow = new AssignmentRequest(
                fixture.assignment().title(), fixture.assignment().description(),
                fixture.assignment().dueDate(), 80);
        assertThatThrownBy(() -> assignmentService.update(fixture.assignment().id(), tooLow))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("меньше уже выставленной оценки 90");

        AssignmentRequest allowed = new AssignmentRequest(
                "Updated assignment", "Updated description",
                Instant.now().plus(12, ChronoUnit.DAYS), 90);
        AssignmentResponse updated = assignmentService.update(fixture.assignment().id(), allowed);
        assertThat(updated.maxScore()).isEqualTo(90);
        assertThat(updated.title()).isEqualTo("Updated assignment");
    }

    @Test
    void deletingSubmissionRemovesItAndUnknownIdsReturnNotFound() {
        Fixture fixture = data.createCourseFixture();
        enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        SubmissionResponse submission = submissionService.submit(fixture.assignment().id(), fixture.student().id(),
                new SubmissionRequest("To be deleted"));

        submissionService.delete(submission.id());

        assertThat(submissionRepository.existsById(submission.id())).isFalse();
        assertThatThrownBy(() -> submissionService.get(submission.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Решение");
        assertThatThrownBy(() -> submissionService.submit(999_999L, fixture.student().id(),
                new SubmissionRequest("No assignment")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Задание");
    }
}
