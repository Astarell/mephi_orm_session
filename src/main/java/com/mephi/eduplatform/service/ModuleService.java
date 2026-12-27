package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CourseDtos.ModuleRequest;
import com.mephi.eduplatform.dto.CourseDtos.ModuleResponse;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Module;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.ModuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ModuleService {

    private final ModuleRepository moduleRepository;
    private final CourseRepository courseRepository;

    @Transactional
    public ModuleResponse addModule(Long courseId, ModuleRequest request) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", courseId));

        int orderIndex = resolveOrderIndex(courseId, request.orderIndex());
        Module module = new Module();
        module.setTitle(request.title().trim());
        module.setDescription(trimToNull(request.description()));
        module.setOrderIndex(orderIndex);
        course.addModule(module);

        Module saved = moduleRepository.saveAndFlush(module);
        log.info("Module #{} '{}' added to course #{} with order {}", saved.getId(), saved.getTitle(), courseId,
                orderIndex);
        return ModuleResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ModuleResponse get(Long id) {
        return ModuleResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<ModuleResponse> listByCourse(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResourceNotFoundException("Курс", courseId);
        }
        return moduleRepository.findByCourseIdOrderByOrderIndexAsc(courseId).stream()
                .map(ModuleResponse::from)
                .toList();
    }

    @Transactional
    public ModuleResponse update(Long id, ModuleRequest request) {
        Module module = getEntity(id);
        Long courseId = module.getCourse().getId();
        if (request.orderIndex() != null && request.orderIndex() != module.getOrderIndex()) {
            if (moduleRepository.existsByCourseIdAndOrderIndex(courseId, request.orderIndex())) {
                throw new ConflictException("В курсе #" + courseId + " уже есть модуль с порядковым номером "
                        + request.orderIndex());
            }
            module.setOrderIndex(request.orderIndex());
        }
        module.setTitle(request.title().trim());
        module.setDescription(trimToNull(request.description()));

        Module saved = moduleRepository.saveAndFlush(module);
        log.info("Module #{} updated", id);
        return ModuleResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Module module = getEntity(id);
        Course course = module.getCourse();

        course.removeModule(module);
        moduleRepository.flush();
        log.info("Module #{} deleted with its lessons, quiz and progress records", id);
    }

    private int resolveOrderIndex(Long courseId, Integer requestedOrder) {
        if (requestedOrder != null) {
            if (moduleRepository.existsByCourseIdAndOrderIndex(courseId, requestedOrder)) {
                throw new ConflictException("В курсе #" + courseId + " уже есть модуль с порядковым номером "
                        + requestedOrder);
            }
            return requestedOrder;
        }
        return moduleRepository.findTopByCourseIdOrderByOrderIndexDesc(courseId)
                .map(module -> module.getOrderIndex() + 1)
                .orElse(1);
    }

    private Module getEntity(Long id) {
        return moduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль", id));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
