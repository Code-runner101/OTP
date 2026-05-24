package org.example.service;

import org.example.dao.OtpCodeDao;
import org.example.dao.OtpConfigDao;
import org.example.model.AuthenticatedUser;
import org.example.model.DeliveryChannel;
import org.example.model.OtpCode;
import org.example.model.OtpConfig;
import org.example.security.CodeHasher;
import org.example.service.notification.EmailNotificationService;
import org.example.service.notification.FileNotificationService;
import org.example.service.notification.SmsNotificationService;
import org.example.service.notification.TelegramNotificationService;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class OtpService {
    private final OtpConfigDao otpConfigDao;
    private final OtpCodeDao otpCodeDao;
    private final EmailNotificationService emailService;
    private final SmsNotificationService smsService;
    private final TelegramNotificationService telegramService;
    private final FileNotificationService fileService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final CodeHasher codeHasher = new CodeHasher();

    public OtpService(
            OtpConfigDao otpConfigDao,
            OtpCodeDao otpCodeDao,
            EmailNotificationService emailService,
            SmsNotificationService smsService,
            TelegramNotificationService telegramService,
            FileNotificationService fileService
    ) {
        this.otpConfigDao = otpConfigDao;
        this.otpCodeDao = otpCodeDao;
        this.emailService = emailService;
        this.smsService = smsService;
        this.telegramService = telegramService;
        this.fileService = fileService;
    }

    public GenerateResult generate(
            AuthenticatedUser user,
            String operationId,
            List<DeliveryChannel> channels,
            Map<DeliveryChannel, String> destinations
    ) {
        if (operationId == null || operationId.isBlank() || operationId.length() > 128) {
            throw new ServiceException(400, "operationId is required and must be shorter than 129 characters");
        }
        if (channels == null || channels.isEmpty()) {
            throw new ServiceException(400, "At least one delivery channel is required");
        }

        OtpConfig config = otpConfigDao.get();
        String code = generateNumericCode(config.codeLength());
        LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(config.ttlSeconds());

        otpCodeDao.expireActiveForOperation(user.id(), operationId);
        OtpCode otpCode = otpCodeDao.create(user.id(), operationId, codeHasher.hash(code), expiresAt);
        for (DeliveryChannel channel : channels) {
            send(channel, destinations.get(channel), code, operationId, user.login());
        }
        return new GenerateResult(otpCode.operationId(), otpCode.expiresAt(), channels);
    }

    public ValidationResult validate(AuthenticatedUser user, String operationId, String code) {
        if (operationId == null || operationId.isBlank() || code == null || code.isBlank()) {
            throw new ServiceException(400, "operationId and code are required");
        }
        OtpCode otpCode = otpCodeDao.findActive(user.id(), operationId)
                .orElseThrow(() -> new ServiceException(404, "Active OTP code not found"));
        if (LocalDateTime.now().isAfter(otpCode.expiresAt())) {
            otpCodeDao.expireOldActiveCodes();
            throw new ServiceException(400, "OTP code is expired");
        }
        if (!codeHasher.matches(code, otpCode.codeHash())) {
            throw new ServiceException(400, "Invalid OTP code");
        }
        otpCodeDao.markUsed(otpCode.id());
        return new ValidationResult(true, "OTP code validated");
    }

    private void send(DeliveryChannel channel, String destination, String code, String operationId, String login) {
        try {
            switch (channel) {
                case EMAIL -> emailService.sendCode(requiredDestination(channel, destination), code);
                case SMS -> smsService.sendCode(requiredDestination(channel, destination), code);
                case TELEGRAM -> telegramService.sendCode(requiredDestination(channel, destination), code);
                case FILE -> fileService.sendCode(login + ":" + operationId, code);
            }
        } catch (RuntimeException e) {
            throw new ServiceException(502, "Failed to send OTP via " + channel + ": " + e.getMessage());
        }
    }

    private String requiredDestination(DeliveryChannel channel, String destination) {
        if (destination == null || destination.isBlank()) {
            throw new ServiceException(400, "Destination is required for channel " + channel);
        }
        return destination;
    }

    private String generateNumericCode(int length) {
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(secureRandom.nextInt(10));
        }
        return builder.toString();
    }

    public record GenerateResult(String operationId, LocalDateTime expiresAt, List<DeliveryChannel> channels) {
    }

    public record ValidationResult(boolean valid, String message) {
    }
}
