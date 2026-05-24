package org.example.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

public class FileNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(FileNotificationService.class);

    public void sendCode(String destination, String code) {
        try {
            String line = "%s FILE %s code=%s%n".formatted(LocalDateTime.now(), destination, code);
            Files.writeString(Path.of("otp-codes.txt"), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            logger.info("OTP code saved to otp-codes.txt for {}", destination);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save OTP code to file", e);
        }
    }
}
