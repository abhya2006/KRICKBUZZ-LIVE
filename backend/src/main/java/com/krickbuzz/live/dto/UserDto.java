package com.krickbuzz.live.dto;

import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;

import java.time.Instant;
import java.util.UUID;

/**
 * Public view of a user. Never includes the password hash.
 */
public record UserDto(
        UUID id,
        String username,
        String email,
        String displayName,
        Role role,
        String avatarUrl,
        Instant createdAt
) {
    public static UserDto from(User user) {
        return new UserDto(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getAvatarUrl(),
                user.getCreatedAt()
        );
    }
}
