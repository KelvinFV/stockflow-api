package com.stockflow.security;

import java.time.Instant;
import java.util.UUID;

public record AppUserResponse(UUID id, String email, AppRole role, boolean active, Instant createdAt) {

    static AppUserResponse from(AppUser user) {
        return new AppUserResponse(user.getId(), user.getEmail(), user.getRole(),
                user.isActive(), user.getCreatedAt());
    }
}
