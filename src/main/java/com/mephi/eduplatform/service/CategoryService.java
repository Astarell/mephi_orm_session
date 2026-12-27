package com.mephi.eduplatform.service;

import com.mephi.eduplatform.dto.CatalogDtos.CategoryRequest;
import com.mephi.eduplatform.dto.CatalogDtos.CategoryResponse;
import com.mephi.eduplatform.entity.Category;
import com.mephi.eduplatform.exception.ConflictException;
import com.mephi.eduplatform.exception.ResourceNotFoundException;
import com.mephi.eduplatform.repository.CategoryRepository;
import com.mephi.eduplatform.repository.CourseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CourseRepository courseRepository;

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Категория '" + name + "' уже существует");
        }
        Category category = new Category();
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        Category saved = categoryRepository.saveAndFlush(category);
        log.info("Category #{} created: {}", saved.getId(), saved.getName());
        return CategoryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(Long id) {
        return CategoryResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getEntity(id);
        String name = request.name().trim();
        categoryRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Категория '" + name + "' уже существует");
                });
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        Category saved = categoryRepository.saveAndFlush(category);
        log.info("Category #{} updated", id);
        return CategoryResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Category category = getEntity(id);
        if (courseRepository.existsByCategoryId(id)) {
            throw new ConflictException("Нельзя удалить категорию #" + id
                    + ": к ней привязаны курсы. Сначала удалите или перенесите курсы");
        }
        categoryRepository.delete(category);
        categoryRepository.flush();
        log.info("Category #{} deleted", id);
    }

    public Category getEntity(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Категория", id));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
