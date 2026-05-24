package org.example.model;

import java.time.LocalDateTime;

public record OtpCode(
        long id,
        long userId,
        String operationId,
        String codeHash,
        OtpStatus status,
        LocalDateTime expiresAt,
        LocalDateTime createdAt,
        LocalDateTime usedAt
) {
}
