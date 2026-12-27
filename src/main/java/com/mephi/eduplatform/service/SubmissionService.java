package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.AssignmentDtos.GradeRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionRequest;
import com.mephi.eduplatform.dto.AssignmentDtos.SubmissionResponse;
import com.mephi.eduplatform.entity.Assignment;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Submission;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.NotificationType;
import com.mephi.eduplatform.entity.enums.SubmissionStatus;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.AssignmentRepository;
import com.mephi.eduplatform.repository.SubmissionRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final EnrollmentPolicy enrollmentPolicy;
    private final NotificationService notificationService;

    @Transactional
    public SubmissionResponse submit(Long assignmentId, Long studentId, SubmissionRequest request) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Задание", assignmentId));
        Course course = assignment.getLesson().getModule().getCourse();
        User student = enrollmentPolicy.requireStudent(studentId);
        enrollmentPolicy.requireEnrollment(studentId, course.getId());

        if (submissionRepository.existsByAssignmentIdAndStudentId(assignmentId, studentId)) {
            throw new ConflictException("Студент #" + studentId + " уже отправил решение по заданию #"
                    + assignmentId + ". Повторная отправка запрещена");
        }

        Submission submission = new Submission();
        assignment.addSubmission(submission);
        submission.setStudent(student);
        submission.setContent(request.content().trim());
        submission.setSubmittedAt(Instant.now());
        submission.setStatus(SubmissionStatus.SUBMITTED);

        Submission saved = submissionRepository.saveAndFlush(submission);
        notificationService.notify(course.getTeacher(), NotificationType.SUBMISSION_RECEIVED,
                "Новое решение на проверку",
                "Студент " + student.getName() + " отправил решение задания «" + assignment.getTitle()
                        + "» в курсе «" + course.getTitle() + "».");
        log.info("Student #{} submitted assignment #{} (submission #{})", studentId, assignmentId, saved.getId());
        return SubmissionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public SubmissionResponse get(Long id) {
        return SubmissionResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<SubmissionResponse> list(Long assignmentId, Long studentId) {
        List<Submission> submissions;
        if (assignmentId != null) {
            if (!assignmentRepository.existsById(assignmentId)) {
                throw new ResourceNotFoundException("Задание", assignmentId);
            }
            submissions = submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId);
        } else if (studentId != null) {
            if (!userRepository.existsById(studentId)) {
                throw new ResourceNotFoundException("Пользователь", studentId);
            }
            submissions = submissionRepository.findByStudentIdOrderBySubmittedAtDesc(studentId);
        } else {
            submissions = submissionRepository.findAllByOrderBySubmittedAtDesc();
        }
        return submissions.stream().map(SubmissionResponse::from).toList();
    }

    @Transactional
    public SubmissionResponse updateContent(Long id, SubmissionRequest request) {
        Submission submission = getEntity(id);
        if (submission.getStatus() == SubmissionStatus.GRADED) {
            throw new ConflictException("Решение #" + id + " уже проверено; изменить его нельзя");
        }
        submission.setContent(request.content().trim());
        Submission saved = submissionRepository.saveAndFlush(submission);
        log.info("Submission #{} content updated", id);
        return SubmissionResponse.from(saved);
    }

    @Transactional
    public SubmissionResponse grade(Long id, GradeRequest request) {
        Submission submission = getEntity(id);
        Assignment assignment = submission.getAssignment();
        if (request.score() > assignment.getMaxScore()) {
            throw new BadRequestException("Оценка " + request.score() + " превышает максимальный балл задания ("
                    + assignment.getMaxScore() + ")");
        }

        submission.setScore(request.score());
        submission.setFeedback(trimToNull(request.feedback()));
        submission.setStatus(SubmissionStatus.GRADED);
        submission.setGradedAt(Instant.now());
        Submission saved = submissionRepository.saveAndFlush(submission);

        notificationService.notify(submission.getStudent(), NotificationType.SUBMISSION_GRADED,
                "Работа проверена",
                "Задание «" + assignment.getTitle() + "» оценено: " + saved.getScore() + " из "
                        + assignment.getMaxScore() + ".");
        log.info("Submission #{} graded: {}/{}", id, saved.getScore(), assignment.getMaxScore());
        return SubmissionResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Submission submission = getEntity(id);
        Assignment assignment = submission.getAssignment();

        assignment.removeSubmission(submission);
        submissionRepository.flush();
        log.info("Submission #{} deleted", id);
    }

    private Submission getEntity(Long id) {
        return submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Решение", id));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
