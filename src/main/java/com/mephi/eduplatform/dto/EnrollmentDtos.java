package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.Certificate;
import com.mephi.eduplatform.entity.Enrollment;
import com.mephi.eduplatform.entity.LessonProgress;
import com.mephi.eduplatform.entity.enums.EnrollmentStatus;
import lombok.NoArgsConstructor;

import java.time.Instant;

@NoArgsConstructor
public final class EnrollmentDtos {

    public record CertificateResponse(
            Long id,
            String certificateNumber,
            Instant issuedAt,
            Long enrollmentId,
            Long studentId,
            String studentName,
            Long courseId,
            String courseTitle
    ) {
        public static CertificateResponse from(Certificate certificate) {
            Enrollment enrollment = certificate.getEnrollment();
            return new CertificateResponse(
                    certificate.getId(),
                    certificate.getCertificateNumber(),
                    certificate.getIssuedAt(),
                    enrollment.getId(),
                    enrollment.getStudent().getId(),
                    enrollment.getStudent().getName(),
                    enrollment.getCourse().getId(),
                    enrollment.getCourse().getTitle()
            );
        }
    }

    public record EnrollmentResponse(
            Long id,
            Long courseId,
            String courseTitle,
            Long studentId,
            String studentName,
            String studentEmail,
            EnrollmentStatus status,
            Instant enrolledAt,
            Instant completedAt,
            CertificateResponse certificate
    ) {
        public static EnrollmentResponse from(Enrollment enrollment) {
            return new EnrollmentResponse(
                    enrollment.getId(),
                    enrollment.getCourse().getId(),
                    enrollment.getCourse().getTitle(),
                    enrollment.getStudent().getId(),
                    enrollment.getStudent().getName(),
                    enrollment.getStudent().getEmail(),
                    enrollment.getStatus(),
                    enrollment.getEnrolledAt(),
                    enrollment.getCompletedAt(),
                    enrollment.getCertificate() == null ? null : CertificateResponse.from(enrollment.getCertificate())
            );
        }
    }

    public record LessonProgressResponse(
            Long id,
            Long studentId,
            Long lessonId,
            String lessonTitle,
            Long courseId,
            String courseTitle,
            boolean completed,
            Instant completedAt
    ) {
        public static LessonProgressResponse from(LessonProgress progress) {
            return new LessonProgressResponse(
                    progress.getId(),
                    progress.getStudent().getId(),
                    progress.getLesson().getId(),
                    progress.getLesson().getTitle(),
                    progress.getLesson().getModule().getCourse().getId(),
                    progress.getLesson().getModule().getCourse().getTitle(),
                    progress.isCompleted(),
                    progress.getCompletedAt()
            );
        }
    }
}
