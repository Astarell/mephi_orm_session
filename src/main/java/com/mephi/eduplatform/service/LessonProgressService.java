package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.EnrollmentDtos.LessonProgressResponse;
import com.mephi.eduplatform.entity.Lesson;
import com.mephi.eduplatform.entity.LessonProgress;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.LessonProgressRepository;
import com.mephi.eduplatform.repository.LessonRepository;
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
public class LessonProgressService {

    private final LessonProgressRepository lessonProgressRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final EnrollmentPolicy enrollmentPolicy;

    @Transactional
    public LessonProgressResponse completeLesson(Long lessonId, Long studentId) {
        User student = enrollmentPolicy.requireStudent(studentId);
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок", lessonId));
        Long courseId = lesson.getModule().getCourse().getId();
        enrollmentPolicy.requireEnrollment(student.getId(), courseId);

        LessonProgress progress = lessonProgressRepository.findByStudentIdAndLessonId(studentId, lessonId)
                .orElseGet(() -> {
                    LessonProgress created = new LessonProgress();
                    created.setStudent(student);
                    lesson.addProgress(created);
                    return created;
                });
        if (!progress.isCompleted()) {
            progress.setCompleted(true);
            progress.setCompletedAt(Instant.now());
            progress = lessonProgressRepository.saveAndFlush(progress);
            log.info("Student #{} completed lesson #{}", studentId, lessonId);
        }
        return LessonProgressResponse.from(progress);
    }

    @Transactional(readOnly = true)
    public List<LessonProgressResponse> listByStudent(Long studentId, Long courseId) {
        if (!userRepository.existsById(studentId)) {
            throw new ResourceNotFoundException("Пользователь", studentId);
        }
        List<LessonProgress> progress = courseId == null
                ? lessonProgressRepository.findByStudentIdOrderByIdAsc(studentId)
                : lessonProgressRepository.findByStudentIdAndLessonModuleCourseIdOrderByIdAsc(studentId, courseId);
        return progress.stream().map(LessonProgressResponse::from).toList();
    }
}
