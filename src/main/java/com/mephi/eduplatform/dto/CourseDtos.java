package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.Assignment;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Lesson;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.entity.Quiz;
import com.mephi.eduplatform.entity.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@NoArgsConstructor
public final class CourseDtos {

    public record CourseRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String description,
            @NotNull Long categoryId,
            @NotNull Long teacherId,
            @NotNull @Positive @Max(10000) Integer durationHours,
            LocalDate startDate,
            boolean published,
            @Size(max = 20) Set<@NotBlank @Size(max = 60) String> tags
    ) {
    }

    public record CourseSummaryResponse(
            Long id,
            String title,
            String description,
            Long categoryId,
            String categoryName,
            Long teacherId,
            String teacherName,
            Integer durationHours,
            LocalDate startDate,
            boolean published,
            Set<String> tags,
            Instant createdAt
    ) {
        public static CourseSummaryResponse from(Course course) {
            return new CourseSummaryResponse(
                    course.getId(),
                    course.getTitle(),
                    course.getDescription(),
                    course.getCategory().getId(),
                    course.getCategory().getName(),
                    course.getTeacher().getId(),
                    course.getTeacher().getName(),
                    course.getDurationHours(),
                    course.getStartDate(),
                    course.isPublished(),
                    course.getTags().stream()
                            .map(Tag::getName)
                            .collect(Collectors.toCollection(LinkedHashSet::new)),
                    course.getCreatedAt()
            );
        }
    }

    public record CourseResponse(
            Long id,
            String title,
            String description,
            Long categoryId,
            String categoryName,
            Long teacherId,
            String teacherName,
            Integer durationHours,
            LocalDate startDate,
            boolean published,
            Set<String> tags,
            Instant createdAt,
            List<ModuleNode> modules
    ) {
        public static CourseResponse from(Course course) {
            List<ModuleNode> moduleNodes = course.getModules().stream()
                    .map(ModuleNode::from)
                    .toList();
            return new CourseResponse(
                    course.getId(),
                    course.getTitle(),
                    course.getDescription(),
                    course.getCategory().getId(),
                    course.getCategory().getName(),
                    course.getTeacher().getId(),
                    course.getTeacher().getName(),
                    course.getDurationHours(),
                    course.getStartDate(),
                    course.isPublished(),
                    course.getTags().stream()
                            .map(Tag::getName)
                            .collect(Collectors.toCollection(LinkedHashSet::new)),
                    course.getCreatedAt(),
                    moduleNodes
            );
        }
    }

    public record ModuleNode(
            Long id,
            String title,
            String description,
            int orderIndex,
            List<LessonNode> lessons,
            QuizSummary quiz
    ) {
        public static ModuleNode from(Module module) {
            List<LessonNode> lessonNodes = module.getLessons().stream()
                    .map(LessonNode::from)
                    .toList();
            return new ModuleNode(
                    module.getId(),
                    module.getTitle(),
                    module.getDescription(),
                    module.getOrderIndex(),
                    lessonNodes,
                    QuizSummary.from(module.getQuiz())
            );
        }
    }

    public record LessonNode(
            Long id,
            String title,
            String content,
            String videoUrl,
            int orderIndex,
            List<AssignmentSummary> assignments
    ) {
        public static LessonNode from(Lesson lesson) {
            List<AssignmentSummary> assignmentSummaries = lesson.getAssignments().stream()
                    .map(AssignmentSummary::from)
                    .toList();
            return new LessonNode(
                    lesson.getId(),
                    lesson.getTitle(),
                    lesson.getContent(),
                    lesson.getVideoUrl(),
                    lesson.getOrderIndex(),
                    assignmentSummaries
            );
        }
    }

    public record AssignmentSummary(
            Long id,
            String title,
            Instant dueDate,
            Integer maxScore
    ) {
        public static AssignmentSummary from(Assignment assignment) {
            return new AssignmentSummary(
                    assignment.getId(),
                    assignment.getTitle(),
                    assignment.getDueDate(),
                    assignment.getMaxScore()
            );
        }
    }

    public record QuizSummary(
            Long id,
            String title,
            Integer timeLimitMinutes,
            Integer passingScorePercentage,
            int questionsCount
    ) {
        public static QuizSummary from(Quiz quiz) {
            if (quiz == null) {
                return null;
            }
            return new QuizSummary(
                    quiz.getId(),
                    quiz.getTitle(),
                    quiz.getTimeLimitMinutes(),
                    quiz.getPassingScorePercentage(),
                    quiz.getQuestions().size()
            );
        }
    }

    public record ModuleRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            @Min(0) Integer orderIndex
    ) {
    }

    public record ModuleResponse(
            Long id,
            Long courseId,
            String title,
            String description,
            int orderIndex,
            int lessonCount
    ) {
        public static ModuleResponse from(Module module) {
            return new ModuleResponse(
                    module.getId(),
                    module.getCourse().getId(),
                    module.getTitle(),
                    module.getDescription(),
                    module.getOrderIndex(),
                    module.getLessons().size()
            );
        }
    }

    public record LessonRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 20000) String content,
            @Size(max = 500) String videoUrl,
            @Min(0) Integer orderIndex
    ) {
    }

    public record LessonResponse(
            Long id,
            Long moduleId,
            Long courseId,
            String title,
            String content,
            String videoUrl,
            int orderIndex,
            int assignmentsCount
    ) {
        public static LessonResponse from(Lesson lesson) {
            return new LessonResponse(
                    lesson.getId(),
                    lesson.getModule().getId(),
                    lesson.getModule().getCourse().getId(),
                    lesson.getTitle(),
                    lesson.getContent(),
                    lesson.getVideoUrl(),
                    lesson.getOrderIndex(),
                    lesson.getAssignments().size()
            );
        }
    }
}
