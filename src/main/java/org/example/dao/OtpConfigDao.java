package org.example.dao;

import org.example.config.AppConfig;
import org.example.db.DbConnectionFactory;
import org.example.model.OtpConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class OtpConfigDao {
    private final DbConnectionFactory connectionFactory;
    private final AppConfig config;

    public OtpConfigDao(DbConnectionFactory connectionFactory, AppConfig config) {
        this.connectionFactory = connectionFactory;
        this.config = config;
    }

    public OtpConfig get() {
        String sql = "SELECT code_length, ttl_seconds FROM otp_config WHERE singleton = TRUE";
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (resultSet.next()) {
                return new OtpConfig(resultSet.getInt("code_length"), resultSet.getLong("ttl_seconds"));
            }
            return update(config.defaultOtpLength(), config.defaultOtpTtlSeconds());
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to read OTP config", e);
        }
    }

    public OtpConfig update(int codeLength, long ttlSeconds) {
        String sql = """
                INSERT INTO otp_config (singleton, code_length, ttl_seconds, updated_at)
                VALUES (TRUE, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (singleton)
                DO UPDATE SET code_length = EXCLUDED.code_length,
                              ttl_seconds = EXCLUDED.ttl_seconds,
                              updated_at = CURRENT_TIMESTAMP
                RETURNING code_length, ttl_seconds
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, codeLength);
            statement.setLong(2, ttlSeconds);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return new OtpConfig(resultSet.getInt("code_length"), resultSet.getLong("ttl_seconds"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update OTP config", e);
        }
    }
}
