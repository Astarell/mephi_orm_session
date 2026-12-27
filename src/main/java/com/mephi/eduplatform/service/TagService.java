package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CatalogDtos.TagRequest;
import com.mephi.eduplatform.dto.CatalogDtos.TagResponse;
import com.mephi.eduplatform.entity.Course;
import com.mephi.eduplatform.entity.Tag;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CourseRepository;
import com.mephi.eduplatform.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tagRepository;
    private final CourseRepository courseRepository;

    @Transactional
    public TagResponse create(TagRequest request) {
        String name = request.name().trim();
        if (tagRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Тег '" + name + "' уже существует");
        }
        Tag tag = new Tag();
        tag.setName(name);
        Tag saved = tagRepository.saveAndFlush(tag);
        log.info("Tag #{} created: {}", saved.getId(), saved.getName());
        return TagResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public TagResponse get(Long id) {
        return TagResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<TagResponse> list() {
        return tagRepository.findAllByOrderByNameAsc().stream()
                .map(TagResponse::from)
                .toList();
    }

    @Transactional
    public TagResponse update(Long id, TagRequest request) {
        Tag tag = getEntity(id);
        String name = request.name().trim();
        tagRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Тег '" + name + "' уже существует");
                });
        tag.setName(name);
        Tag saved = tagRepository.saveAndFlush(tag);
        log.info("Tag #{} updated", id);
        return TagResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Tag tag = getEntity(id);

        List<Course> courses = courseRepository.findDistinctByTagsId(id);
        for (Course course : courses) {
            course.getTags().remove(tag);
        }
        tag.getCourses().clear();
        tagRepository.flush();
        tagRepository.delete(tag);
        tagRepository.flush();
        log.info("Tag #{} deleted and detached from {} course(s)", id, courses.size());
    }

    public Tag getEntity(Long id) {
        return tagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Тег", id));
    }
}
