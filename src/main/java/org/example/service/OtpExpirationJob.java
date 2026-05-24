package org.example.service;

import org.example.dao.OtpCodeDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class OtpExpirationJob {
    private static final Logger logger = LoggerFactory.getLogger(OtpExpirationJob.class);
    private final OtpCodeDao otpCodeDao;
    private final int intervalSeconds;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public OtpExpirationJob(OtpCodeDao otpCodeDao, int intervalSeconds) {
        this.otpCodeDao = otpCodeDao;
        this.intervalSeconds = intervalSeconds;
    }

    public void start() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int expired = otpCodeDao.expireOldActiveCodes();
                if (expired > 0) {
                    logger.info("Expired {} OTP codes", expired);
                }
            } catch (Exception e) {
                logger.error("OTP expiration job failed", e);
            }
        }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }
}
