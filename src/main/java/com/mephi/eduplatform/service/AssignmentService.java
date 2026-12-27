package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.AssignmentResponse;
import com.mephi.eduplatform.entity.Assignment;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Enrollment;
import com.mephi.eduplatform.entity.Lesson;
import com.mephi.eduplatform.entity.Submission;
import com.mephi.eduplatform.entity.enums.EnrollmentStatus;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.AssignmentRepository;
import com.mephi.eduplatform.repository.EnrollmentRepository;
import com.mephi.eduplatform.repository.LessonRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssignmentService {

    private static final DateTimeFormatter DUE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final AssignmentRepository assignmentRepository;
    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final NotificationService notificationService;

    @Transactional
    public AssignmentResponse create(Long lessonId, AssignmentRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок", lessonId));
        Course course = lesson.getModule().getCourse();

        Assignment assignment = new Assignment();
        assignment.setLesson(lesson);
        assignment.setTitle(request.title().trim());
        assignment.setDescription(request.description().trim());
        assignment.setDueDate(request.dueDate());
        assignment.setMaxScore(request.maxScore());
        assignment.setCreatedAt(Instant.now());
        lesson.addAssignment(assignment);

        Assignment saved = assignmentRepository.saveAndFlush(assignment);
        notifyEnrolledStudents(course, saved);
        log.info("Assignment #{} '{}' created for lesson #{}", saved.getId(), saved.getTitle(), lessonId);
        return AssignmentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AssignmentResponse get(Long id) {
        return AssignmentResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<AssignmentResponse> list(Long lessonId, Long courseId) {
        List<Assignment> assignments;
        if (lessonId != null) {
            if (!lessonRepository.existsById(lessonId)) {
                throw new ResourceNotFoundException("Урок", lessonId);
            }
            assignments = assignmentRepository.findByLessonIdOrderByDueDateAsc(lessonId);
        } else if (courseId != null) {
            assignments = assignmentRepository.findByLessonModuleCourseIdOrderByDueDateAsc(courseId);
        } else {
            assignments = assignmentRepository.findAllByOrderByDueDateAsc();
        }
        return assignments.stream().map(AssignmentResponse::from).toList();
    }

    @Transactional
    public AssignmentResponse update(Long id, AssignmentRequest request) {
        Assignment assignment = getEntity(id);
        Integer highestScore = assignment.getSubmissions().stream()
                .map(Submission::getScore)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(null);
        if (highestScore != null && request.maxScore() < highestScore) {
            throw new ConflictException("Новый максимальный балл (" + request.maxScore()
                    + ") меньше уже выставленной оценки " + highestScore);
        }

        assignment.setTitle(request.title().trim());
        assignment.setDescription(request.description().trim());
        assignment.setDueDate(request.dueDate());
        assignment.setMaxScore(request.maxScore());

        Assignment saved = assignmentRepository.saveAndFlush(assignment);
        log.info("Assignment #{} updated", id);
        return AssignmentResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Assignment assignment = getEntity(id);
        Lesson lesson = assignment.getLesson();

        lesson.removeAssignment(assignment);
        assignmentRepository.flush();
        log.info("Assignment #{} deleted with its submissions", id);
    }

    private void notifyEnrolledStudents(Course course, Assignment assignment) {
        List<Enrollment> enrollments = enrollmentRepository.findByCourseIdOrderByEnrolledAtAsc(course.getId());
        String due = DUE_DATE_FORMAT.format(assignment.getDueDate());
        for (Enrollment enrollment : enrollments) {
            if (enrollment.getStatus() != EnrollmentStatus.CANCELLED) {
                notificationService.notify(enrollment.getStudent(), NotificationType.ASSIGNMENT_CREATED,
                        "Новое задание в курсе",
                        "В курсе «" + course.getTitle() + "» добавлено задание «" + assignment.getTitle()
                                + "». Срок сдачи: " + due + ".");
            }
        }
    }

    private Assignment getEntity(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Задание", id));
    }
}
