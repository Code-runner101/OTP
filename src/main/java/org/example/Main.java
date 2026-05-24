package org.example;

import com.sun.net.httpserver.HttpServer;
import org.example.api.AdminHandler;
import org.example.api.AuthHandler;
import org.example.api.OtpHandler;
import org.example.config.AppConfig;
import org.example.dao.OtpCodeDao;
import org.example.dao.OtpConfigDao;
import org.example.dao.UserDao;
import org.example.db.DatabaseMigrator;
import org.example.db.DbConnectionFactory;
import org.example.security.TokenService;
import org.example.service.AdminService;
import org.example.service.AuthService;
import org.example.service.OtpExpirationJob;
import org.example.service.OtpService;
import org.example.service.notification.EmailNotificationService;
import org.example.service.notification.FileNotificationService;
import org.example.service.notification.SmsNotificationService;
import org.example.service.notification.TelegramNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        try {
            AppConfig config = AppConfig.load();
            DbConnectionFactory connectionFactory = new DbConnectionFactory(config);
            new DatabaseMigrator(connectionFactory, config).migrate();

            UserDao userDao = new UserDao(connectionFactory);
            OtpConfigDao otpConfigDao = new OtpConfigDao(connectionFactory, config);
            OtpCodeDao otpCodeDao = new OtpCodeDao(connectionFactory);

            TokenService tokenService = new TokenService(config.tokenSecret(), config.tokenTtlSeconds());
            AuthService authService = new AuthService(userDao, tokenService);
            AdminService adminService = new AdminService(userDao, otpConfigDao);
            OtpService otpService = new OtpService(
                    otpConfigDao,
                    otpCodeDao,
                    new EmailNotificationService(),
                    new SmsNotificationService(),
                    new TelegramNotificationService(),
                    new FileNotificationService()
            );

            OtpExpirationJob expirationJob = new OtpExpirationJob(otpCodeDao, config.otpExpirationCheckIntervalSeconds());
            expirationJob.start();

            HttpServer server = HttpServer.create(new InetSocketAddress(config.serverPort()), 0);
            server.createContext("/api/auth", new AuthHandler(authService));
            server.createContext("/api/admin", new AdminHandler(adminService, tokenService));
            server.createContext("/api/otp", new OtpHandler(otpService, tokenService));
            server.setExecutor(Executors.newFixedThreadPool(16));
            server.start();

            logger.info("OTP service started on http://localhost:{}", config.serverPort());
        } catch (Exception e) {
            logger.error("Failed to start OTP service", e);
            System.exit(1);
        }
    }
}
