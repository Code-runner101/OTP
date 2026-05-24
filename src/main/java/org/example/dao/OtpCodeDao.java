package org.example.dao;

import org.example.db.DbConnectionFactory;
import org.example.model.OtpCode;
import org.example.model.OtpStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

public class OtpCodeDao {
    private final DbConnectionFactory connectionFactory;

    public OtpCodeDao(DbConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    public OtpCode create(long userId, String operationId, String codeHash, LocalDateTime expiresAt) {
        String sql = """
                INSERT INTO otp_codes (user_id, operation_id, code_hash, status, expires_at)
                VALUES (?, ?, ?, 'ACTIVE', ?)
                RETURNING id, user_id, operation_id, code_hash, status, expires_at, created_at, used_at
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, operationId);
            statement.setString(3, codeHash);
            statement.setTimestamp(4, Timestamp.valueOf(expiresAt));
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return mapOtpCode(resultSet);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to create OTP code", e);
        }
    }

    public Optional<OtpCode> findActive(long userId, String operationId) {
        String sql = """
                SELECT id, user_id, operation_id, code_hash, status, expires_at, created_at, used_at
                FROM otp_codes
                WHERE user_id = ? AND operation_id = ? AND status = 'ACTIVE'
                ORDER BY created_at DESC
                LIMIT 1
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, operationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapOtpCode(resultSet));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to find active OTP code", e);
        }
    }

    public void expireActiveForOperation(long userId, String operationId) {
        String sql = "UPDATE otp_codes SET status = 'EXPIRED' WHERE user_id = ? AND operation_id = ? AND status = 'ACTIVE'";
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setString(2, operationId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to expire previous OTP codes", e);
        }
    }

    public void markUsed(long id) {
        String sql = "UPDATE otp_codes SET status = 'USED', used_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 'ACTIVE'";
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to mark OTP code as used", e);
        }
    }

    public int expireOldActiveCodes() {
        String sql = "UPDATE otp_codes SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND expires_at <= CURRENT_TIMESTAMP";
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to expire old OTP codes", e);
        }
    }

    private OtpCode mapOtpCode(ResultSet resultSet) throws SQLException {
        Timestamp usedAt = resultSet.getTimestamp("used_at");
        return new OtpCode(
                resultSet.getLong("id"),
                resultSet.getLong("user_id"),
                resultSet.getString("operation_id"),
                resultSet.getString("code_hash"),
                OtpStatus.valueOf(resultSet.getString("status")),
                resultSet.getTimestamp("expires_at").toLocalDateTime(),
                resultSet.getTimestamp("created_at").toLocalDateTime(),
                usedAt == null ? null : usedAt.toLocalDateTime()
        );
    }
}
