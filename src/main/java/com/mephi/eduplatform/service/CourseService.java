package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CourseDtos.CourseRequest;
import com.mephi.eduplatform.dto.CourseDtos.CourseResponse;
import com.mephi.eduplatform.dto.CourseDtos.CourseSummaryResponse;
import com.mephi.eduplatform.entity.Category;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Tag;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.Role;
import com.mephi.eduplatform.exception.BadRequestException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CategoryRepository;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.TagRepository;
import com.mephi.eduplatform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TagRepository tagRepository;

    @Transactional
    public CourseResponse create(CourseRequest request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Категория", request.categoryId()));
        User teacher = resolveTeacher(request.teacherId());

        Course course = new Course();
        course.setTitle(request.title().trim());
        course.setDescription(request.description().trim());
        course.setCategory(category);
        course.setTeacher(teacher);
        course.setDurationHours(request.durationHours());
        course.setStartDate(request.startDate());
        course.setPublished(request.published());
        course.setCreatedAt(Instant.now());
        course.setTags(resolveTags(request.tags()));

        Course saved = courseRepository.saveAndFlush(course);
        log.info("Course #{} '{}' created (teacher #{}, category #{})",
                saved.getId(), saved.getTitle(), teacher.getId(), category.getId());
        return CourseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public CourseResponse get(Long id) {
        Course course = courseRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", id));
        return CourseResponse.from(course);
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> list(Long categoryId, Long teacherId, String tag, String search) {
        String tagFilter = tag == null ? "" : tag.trim();
        String searchFilter = search == null ? "" : search.trim();
        return courseRepository.search(categoryId, teacherId, tagFilter, searchFilter).stream()
                .map(CourseSummaryResponse::from)
                .toList();
    }

    @Transactional
    public CourseResponse update(Long id, CourseRequest request) {
        Course course = courseRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", id));
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Категория", request.categoryId()));
        User teacher = resolveTeacher(request.teacherId());

        course.setTitle(request.title().trim());
        course.setDescription(request.description().trim());
        course.setCategory(category);
        course.setTeacher(teacher);
        course.setDurationHours(request.durationHours());
        course.setStartDate(request.startDate());
        course.setPublished(request.published());
        course.setTags(resolveTags(request.tags()));

        Course saved = courseRepository.saveAndFlush(course);
        log.info("Course #{} updated", saved.getId());
        return CourseResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Course course = courseRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Курс", id));
        int modules = course.getModules().size();
        int enrollments = course.getEnrollments().size();
        log.info("Deleting course #{} '{}' with {} module(s) and {} enrollment(s); "
                + "related learning data will be removed by cascade", id, course.getTitle(), modules, enrollments);
        courseRepository.delete(course);
        courseRepository.flush();
        log.info("Course #{} deleted", id);
    }

    private User resolveTeacher(Long teacherId) {
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь", teacherId));
        if (teacher.getRole() != Role.TEACHER) {
            throw new BadRequestException("Пользователь #" + teacherId + " не является преподавателем (роль: "
                    + teacher.getRole() + ")");
        }
        return teacher;
    }

    private Set<Tag> resolveTags(Set<String> names) {
        Set<Tag> result = new LinkedHashSet<>();
        if (names == null) {
            return result;
        }
        for (String rawName : names) {
            if (rawName == null || rawName.isBlank()) {
                continue;
            }
            String name = rawName.trim();
            Tag tag = tagRepository.findByNameIgnoreCase(name)
                    .orElseGet(() -> {
                        Tag created = new Tag();
                        created.setName(name);
                        return tagRepository.save(created);
                    });
            result.add(tag);
        }
        return result;
    }
}
