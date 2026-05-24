package org.example.model;

import java.time.LocalDateTime;

public record User(
        long id,
        String login,
        String passwordHash,
        Role role,
        LocalDateTime createdAt
) {
}
