package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.EnrollmentDtos.CertificateResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.EnrollmentResponse;
import com.mephi.eduplatform.dto.EnrollmentDtos.LessonProgressResponse;
import com.mephi.eduplatform.dto.ReviewDtos.NotificationResponse;
import com.mephi.eduplatform.entity.enums.EnrollmentStatus;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CertificateRepository;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.support.AbstractIntegrationTest;
import com.mephi.eduplatform.support.TestDataFactory.Fixture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class EnrollmentIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private CertificateService certificateService;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private LessonProgressService lessonProgressService;
    @Autowired
    private EnrollmentRepository enrollmentRepository;
    @Autowired
    private CertificateRepository certificateRepository;

    @Test
    void enrollCreatesActiveEnrollmentNotificationAndBothLists() {
        Fixture fixture = data.createCourseFixture();

        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThat(enrollment.status()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(enrollment.certificate()).isNull();
        assertThat(enrollmentService.get(enrollment.id()).studentEmail()).isEqualTo(fixture.student().email());

        List<EnrollmentResponse> byCourse = enrollmentService.listByCourse(fixture.course().id());
        assertThat(byCourse).extracting(EnrollmentResponse::studentId).containsExactly(fixture.student().id());

        List<EnrollmentResponse> byStudent = enrollmentService.listByStudent(fixture.student().id());
        assertThat(byStudent).extracting(EnrollmentResponse::courseId).containsExactly(fixture.course().id());

        List<NotificationResponse> notifications = notificationService.listByUser(fixture.student().id());
        assertThat(notifications).isNotEmpty();
        assertThat(notifications.getFirst().type()).isEqualTo(NotificationType.ENROLLMENT);
        assertThat(notifications.getFirst().message()).contains(fixture.course().title());
        assertThat(notifications.getFirst().read()).isFalse();
    }

    @Test
    void enrollRejectsNonStudentsAndUnknownEntities() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> enrollmentService.enroll(fixture.course().id(), fixture.teacher().id()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("только пользователь с ролью STUDENT");

        assertThatThrownBy(() -> enrollmentService.enroll(999_999L, fixture.student().id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Курс");
        assertThatThrownBy(() -> enrollmentService.enroll(fixture.course().id(), 888_888L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Пользователь");
    }

    @Test
    void completingEnrollmentIssuesSingleCertificateAndSecondCompletionConflicts() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());

        assertThatThrownBy(() -> enrollmentService.getCertificate(enrollment.id()))
                .isInstanceOf(ResourceNotFoundException.class);

        EnrollmentResponse completed = enrollmentService.complete(enrollment.id());

        assertThat(completed.status()).isEqualTo(EnrollmentStatus.COMPLETED);
        assertThat(completed.completedAt()).isNotNull();
        assertThat(completed.certificate()).isNotNull();
        CertificateResponse certificate = completed.certificate();
        assertThat(certificate.certificateNumber()).startsWith("CERT-");
        assertThat(certificate.studentId()).isEqualTo(fixture.student().id());
        assertThat(certificate.courseId()).isEqualTo(fixture.course().id());

        assertThat(enrollmentService.getCertificate(enrollment.id()).certificateNumber())
                .isEqualTo(certificate.certificateNumber());
        assertThat(certificateService.get(certificate.id()).enrollmentId()).isEqualTo(enrollment.id());
        assertThat(certificateService.listByStudent(fixture.student().id()))
                .extracting(CertificateResponse::id)
                .containsExactly(certificate.id());
        assertThat(certificateRepository.existsByEnrollmentId(enrollment.id())).isTrue();

        assertThatThrownBy(() -> enrollmentService.complete(enrollment.id()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("уже завершена");

        List<NotificationResponse> notifications = notificationService.listByUser(fixture.student().id());
        assertThat(notifications).anyMatch(n -> n.type() == NotificationType.COURSE_COMPLETED);
    }

    @Test
    void unenrollDeletesEnrollmentAndCascadesCertificateAndAllowsReEnrollment() {
        Fixture fixture = data.createCourseFixture();
        EnrollmentResponse enrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        EnrollmentResponse completed = enrollmentService.complete(enrollment.id());
        Long certificateId = completed.certificate().id();

        enrollmentService.unenroll(enrollment.id());

        assertThat(enrollmentRepository.existsById(enrollment.id())).isFalse();
        assertThat(certificateRepository.existsById(certificateId)).isFalse();
        assertThatThrownBy(() -> enrollmentService.get(enrollment.id()))
                .isInstanceOf(ResourceNotFoundException.class);

        EnrollmentResponse reEnrollment = enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        assertThat(reEnrollment.id()).isNotEqualTo(enrollment.id());
        assertThat(reEnrollment.status()).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void lessonCompletionRequiresEnrollmentIsIdempotentAndCanBeFilteredByCourse() {
        Fixture fixture = data.createCourseFixture();

        assertThatThrownBy(() -> lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.student().id()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не записан на курс");
        assertThatThrownBy(() -> lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.teacher().id()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("не является студентом");

        enrollmentService.enroll(fixture.course().id(), fixture.student().id());
        LessonProgressResponse first = lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.student().id());
        LessonProgressResponse second = lessonProgressService.completeLesson(fixture.lesson1().id(), fixture.student().id());

        assertThat(first.completed()).isTrue();
        assertThat(first.completedAt()).isNotNull();
        assertThat(first.courseId()).isEqualTo(fixture.course().id());
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.completedAt()).isEqualTo(first.completedAt());

        assertThat(lessonProgressService.listByStudent(fixture.student().id(), fixture.course().id())).hasSize(1);
        assertThat(lessonProgressService.listByStudent(fixture.student().id(), 999_999L)).isEmpty();
        assertThat(lessonProgressService.listByStudent(fixture.student().id(), null)).hasSize(1);
    }
}
