package org.example.service.notification;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Properties;

public class EmailNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationService.class);
    private final Properties config;
    private final String username;
    private final String password;
    private final String fromEmail;
    private final Session session;
    private final boolean emulatorMode;

    public EmailNotificationService() {
        this.config = AppConfig.loadProperties("email.properties");
        this.emulatorMode = !"smtp".equalsIgnoreCase(config.getProperty("email.mode", "emulator"));
        this.username = config.getProperty("email.username");
        this.password = config.getProperty("email.password");
        this.fromEmail = config.getProperty("email.from", username);
        this.session = Session.getInstance(config, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });
    }

    public void sendCode(String toEmail, String code) {
        if (emulatorMode) {
            writeEmulatorMessage("otp-email-emulator.log", toEmail, code);
            return;
        }
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            message.setSubject("Your OTP Code");
            message.setText("Your verification code is: " + code);
            Transport.send(message);
            logger.info("Email OTP sent to {}", toEmail);
        } catch (MessagingException e) {
            throw new IllegalStateException("Failed to send email", e);
        }
    }

    private void writeEmulatorMessage(String fileName, String destination, String code) {
        try {
            String line = "%s EMAIL %s code=%s%n".formatted(LocalDateTime.now(), destination, code);
            Files.writeString(Path.of(fileName), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            logger.info("Email emulator wrote OTP for {}", destination);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write email emulator message", e);
        }
    }
}
