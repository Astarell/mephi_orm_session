package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.Assignment;
import com.mephi.eduplatform.entity.Submission;
import com.mephi.eduplatform.entity.enums.SubmissionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

import java.time.Instant;

@NoArgsConstructor
public final class AssignmentDtos {

    public record AssignmentRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String description,
            @NotNull Instant dueDate,
            @NotNull @Positive @Max(1000) Integer maxScore
    ) {
    }

    public record AssignmentResponse(
            Long id,
            Long lessonId,
            String lessonTitle,
            Long courseId,
            String courseTitle,
            String title,
            String description,
            Instant dueDate,
            Integer maxScore,
            Instant createdAt,
            int submissionsCount
    ) {
        public static AssignmentResponse from(Assignment assignment) {
            return new AssignmentResponse(
                    assignment.getId(),
                    assignment.getLesson().getId(),
                    assignment.getLesson().getTitle(),
                    assignment.getLesson().getModule().getCourse().getId(),
                    assignment.getLesson().getModule().getCourse().getTitle(),
                    assignment.getTitle(),
                    assignment.getDescription(),
                    assignment.getDueDate(),
                    assignment.getMaxScore(),
                    assignment.getCreatedAt(),
                    assignment.getSubmissions().size()
            );
        }
    }

    public record SubmissionRequest(
            @NotBlank @Size(max = 30000) String content
    ) {
    }

    public record GradeRequest(
            @NotNull @Min(0) Integer score,
            @Size(max = 5000) String feedback
    ) {
    }

    public record SubmissionResponse(
            Long id,
            Long assignmentId,
            String assignmentTitle,
            Long studentId,
            String studentName,
            String content,
            Instant submittedAt,
            Integer score,
            String feedback,
            SubmissionStatus status,
            Instant gradedAt
    ) {
        public static SubmissionResponse from(Submission submission) {
            return new SubmissionResponse(
                    submission.getId(),
                    submission.getAssignment().getId(),
                    submission.getAssignment().getTitle(),
                    submission.getStudent().getId(),
                    submission.getStudent().getName(),
                    submission.getContent(),
                    submission.getSubmittedAt(),
                    submission.getScore(),
                    submission.getFeedback(),
                    submission.getStatus(),
                    submission.getGradedAt()
            );
        }
    }
}
