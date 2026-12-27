package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CourseDtos.LessonRequest;
import com.mephi.eduplatform.dto.CourseDtos.LessonResponse;
import com.mephi.eduplatform.entity.Lesson;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.LessonRepository;
import com.mephi.eduplatform.repository.ModuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LessonService {

    private final LessonRepository lessonRepository;
    private final ModuleRepository moduleRepository;

    @Transactional
    public LessonResponse addLesson(Long moduleId, LessonRequest request) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль", moduleId));

        int orderIndex = resolveOrderIndex(moduleId, request.orderIndex());
        Lesson lesson = new Lesson();
        lesson.setTitle(request.title().trim());
        lesson.setContent(request.content().trim());
        lesson.setVideoUrl(trimToNull(request.videoUrl()));
        lesson.setOrderIndex(orderIndex);
        module.addLesson(lesson);

        Lesson saved = lessonRepository.saveAndFlush(lesson);
        log.info("Lesson #{} '{}' added to module #{} with order {}", saved.getId(), saved.getTitle(), moduleId,
                orderIndex);
        return LessonResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public LessonResponse get(Long id) {
        return LessonResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<LessonResponse> listByModule(Long moduleId) {
        if (!moduleRepository.existsById(moduleId)) {
            throw new ResourceNotFoundException("Модуль", moduleId);
        }
        return lessonRepository.findByModuleIdOrderByOrderIndexAsc(moduleId).stream()
                .map(LessonResponse::from)
                .toList();
    }

    @Transactional
    public LessonResponse update(Long id, LessonRequest request) {
        Lesson lesson = getEntity(id);
        Long moduleId = lesson.getModule().getId();
        if (request.orderIndex() != null && request.orderIndex() != lesson.getOrderIndex()) {
            if (lessonRepository.existsByModuleIdAndOrderIndex(moduleId, request.orderIndex())) {
                throw new ConflictException("В модуле #" + moduleId + " уже есть урок с порядковым номером "
                        + request.orderIndex());
            }
            lesson.setOrderIndex(request.orderIndex());
        }
        lesson.setTitle(request.title().trim());
        lesson.setContent(request.content().trim());
        lesson.setVideoUrl(trimToNull(request.videoUrl()));

        Lesson saved = lessonRepository.saveAndFlush(lesson);
        log.info("Lesson #{} updated", id);
        return LessonResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Lesson lesson = getEntity(id);
        Module module = lesson.getModule();

        module.removeLesson(lesson);
        lessonRepository.flush();
        log.info("Lesson #{} deleted with its assignments, submissions and progress records", id);
    }

    private int resolveOrderIndex(Long moduleId, Integer requestedOrder) {
        if (requestedOrder != null) {
            if (lessonRepository.existsByModuleIdAndOrderIndex(moduleId, requestedOrder)) {
                throw new ConflictException("В модуле #" + moduleId + " уже есть урок с порядковым номером "
                        + requestedOrder);
            }
            return requestedOrder;
        }
        return lessonRepository.findTopByModuleIdOrderByOrderIndexDesc(moduleId)
                .map(lesson -> lesson.getOrderIndex() + 1)
                .orElse(1);
    }

    private Lesson getEntity(Long id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Урок", id));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
