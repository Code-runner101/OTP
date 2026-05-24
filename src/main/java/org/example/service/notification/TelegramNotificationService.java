package org.example.service.notification;

import org.example.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Properties;

public class TelegramNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(TelegramNotificationService.class);
    private final Properties config;
    private final boolean emulatorMode;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public TelegramNotificationService() {
        this.config = AppConfig.loadProperties("telegram.properties");
        this.emulatorMode = !"telegram".equalsIgnoreCase(config.getProperty("telegram.mode", "emulator"));
    }

    public void sendCode(String destinationChatId, String code) {
        if (emulatorMode) {
            writeEmulatorMessage(destinationChatId, code);
            return;
        }
        String token = config.getProperty("telegram.bot.token");
        String apiUrl = config.getProperty("telegram.api.url", "https://api.telegram.org");
        String text = URLEncoder.encode("Your confirmation code is: " + code, StandardCharsets.UTF_8);
        String url = "%s/bot%s/sendMessage?chat_id=%s&text=%s"
                .formatted(apiUrl, token, URLEncoder.encode(destinationChatId, StandardCharsets.UTF_8), text);
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Telegram API returned status " + response.statusCode());
            }
            logger.info("Telegram OTP sent to chat {}", destinationChatId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Telegram request was interrupted", e);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to send Telegram message", e);
        }
    }

    private void writeEmulatorMessage(String destination, String code) {
        try {
            String line = "%s TELEGRAM %s code=%s%n".formatted(LocalDateTime.now(), destination, code);
            Files.writeString(Path.of("otp-telegram-emulator.log"), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            logger.info("Telegram emulator wrote OTP for chat {}", destination);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write Telegram emulator message", e);
        }
    }
}
