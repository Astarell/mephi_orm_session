package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.Category;
import com.mephi.eduplatform.entity.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

@NoArgsConstructor
public final class CatalogDtos {

    public record CategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 2000) String description
    ) {
    }

    public record CategoryResponse(
            Long id,
            String name,
            String description,
            int coursesCount
    ) {
        public static CategoryResponse from(Category category) {
            return new CategoryResponse(
                    category.getId(),
                    category.getName(),
                    category.getDescription(),
                    category.getCourses().size()
            );
        }
    }

    public record TagRequest(
            @NotBlank @Size(max = 60) String name
    ) {
    }

    public record TagResponse(
            Long id,
            String name
    ) {
        public static TagResponse from(Tag tag) {
            return new TagResponse(tag.getId(), tag.getName());
        }
    }
}
