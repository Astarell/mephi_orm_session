package com.mephi.eduplatform.dto;

import com.mephi.eduplatform.entity.Profile;
import com.mephi.eduplatform.entity.User;
import com.mephi.eduplatform.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.NoArgsConstructor;

import java.time.Instant;

@NoArgsConstructor
public final class UserDtos {

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 180) String email,
            @NotNull Role role,
            @Size(max = 2000) String bio,
            @Size(max = 500) String avatarUrl,
            @Size(max = 40) String phone
    ) {
    }

    public record UpdateUserRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 180) String email,
            @NotNull Role role,
            @Size(max = 2000) String bio,
            @Size(max = 500) String avatarUrl,
            @Size(max = 40) String phone
    ) {
    }

    public record ProfileResponse(
            Long id,
            String bio,
            String avatarUrl,
            String phone
    ) {
        public static ProfileResponse from(Profile profile) {
            if (profile == null) {
                return null;
            }
            return new ProfileResponse(profile.getId(), profile.getBio(), profile.getAvatarUrl(), profile.getPhone());
        }
    }

    public record UserResponse(
            Long id,
            String name,
            String email,
            Role role,
            Instant createdAt,
            ProfileResponse profile
    ) {
        public static UserResponse from(User user) {
            return new UserResponse(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole(),
                    user.getCreatedAt(),
                    ProfileResponse.from(user.getProfile())
            );
        }
    }
}
