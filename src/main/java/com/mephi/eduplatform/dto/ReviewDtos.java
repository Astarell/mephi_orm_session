package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.CourseReview;
import com.mephi.eduplatform.entity.Notification;
import com.mephi.eduplatform.entity.enums.NotificationType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

import java.time.Instant;

@NoArgsConstructor
public final class ReviewDtos {

    public record ReviewRequest(
            @NotNull @Min(1) @Max(5) Integer rating,
            @NotBlank @Size(max = 5000) String comment
    ) {
    }

    public record ReviewResponse(
            Long id,
            Long courseId,
            String courseTitle,
            Long studentId,
            String studentName,
            Integer rating,
            String comment,
            Instant createdAt
    ) {
        public static ReviewResponse from(CourseReview review) {
            return new ReviewResponse(
                    review.getId(),
                    review.getCourse().getId(),
                    review.getCourse().getTitle(),
                    review.getStudent().getId(),
                    review.getStudent().getName(),
                    review.getRating(),
                    review.getComment(),
                    review.getCreatedAt()
            );
        }
    }

    public record NotificationResponse(
            Long id,
            NotificationType type,
            String title,
            String message,
            boolean read,
            Instant createdAt
    ) {
        public static NotificationResponse from(Notification notification) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getType(),
                    notification.getTitle(),
                    notification.getMessage(),
                    notification.isRead(),
                    notification.getCreatedAt()
            );
        }
    }
}
