package org.example.db;

import org.example.config.AppConfig;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseMigrator {
    private final DbConnectionFactory connectionFactory;
    private final AppConfig config;

    public DatabaseMigrator(DbConnectionFactory connectionFactory, AppConfig config) {
        this.connectionFactory = connectionFactory;
        this.config = config;
    }

    public void migrate() {
        try (Connection connection = connectionFactory.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users (
                        id BIGSERIAL PRIMARY KEY,
                        login VARCHAR(100) NOT NULL UNIQUE,
                        password_hash TEXT NOT NULL,
                        role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN', 'USER')),
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS otp_config (
                        singleton BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (singleton),
                        code_length INTEGER NOT NULL CHECK (code_length BETWEEN 4 AND 12),
                        ttl_seconds BIGINT NOT NULL CHECK (ttl_seconds > 0),
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            statement.executeUpdate("""
                    INSERT INTO otp_config (singleton, code_length, ttl_seconds)
                    VALUES (TRUE, %d, %d)
                    ON CONFLICT (singleton) DO NOTHING
                    """.formatted(config.defaultOtpLength(), config.defaultOtpTtlSeconds()));
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS otp_codes (
                        id BIGSERIAL PRIMARY KEY,
                        user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        operation_id VARCHAR(128) NOT NULL,
                        code_hash TEXT NOT NULL,
                        status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'USED')),
                        expires_at TIMESTAMP NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        used_at TIMESTAMP NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_otp_codes_user_operation_status
                    ON otp_codes (user_id, operation_id, status)
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_otp_codes_expiration
                    ON otp_codes (status, expires_at)
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException("Database migration failed", e);
        }
    }
}
