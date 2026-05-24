package org.example.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public record AppConfig(
        int serverPort,
        String dbUrl,
        String dbUsername,
        String dbPassword,
        String tokenSecret,
        long tokenTtlSeconds,
        int otpExpirationCheckIntervalSeconds,
        int defaultOtpLength,
        long defaultOtpTtlSeconds
) {
    public static AppConfig load() {
        Properties props = loadProperties("application.properties");
        return new AppConfig(
                intValue(props, "server.port", 8080),
                value(props, "db.url", "jdbc:postgresql://localhost:5432/otp_service"),
                value(props, "db.username", "postgres"),
                value(props, "db.password", "postgres"),
                value(props, "security.token.secret", "change-this-secret-before-production"),
                longValue(props, "security.token.ttlSeconds", 3600),
                intValue(props, "otp.expiration.checkIntervalSeconds", 60),
                intValue(props, "otp.default.length", 6),
                longValue(props, "otp.default.ttlSeconds", 300)
        );
    }

    public static Properties loadProperties(String resourceName) {
        Properties props = new Properties();
        try (InputStream inputStream = AppConfig.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (inputStream != null) {
                props.load(inputStream);
            }
            return props;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + resourceName, e);
        }
    }

    private static String value(Properties props, String key, String defaultValue) {
        String envKey = key.toUpperCase().replace('.', '_');
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }
        return props.getProperty(key, defaultValue);
    }

    private static int intValue(Properties props, String key, int defaultValue) {
        return Integer.parseInt(value(props, key, String.valueOf(defaultValue)));
    }

    private static long longValue(Properties props, String key, long defaultValue) {
        return Long.parseLong(value(props, key, String.valueOf(defaultValue)));
    }
}
