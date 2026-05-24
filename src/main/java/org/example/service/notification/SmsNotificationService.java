package org.example.service.notification;

import org.example.config.AppConfig;
import org.jsmpp.bean.Alphabet;
import org.jsmpp.bean.BindType;
import org.jsmpp.bean.ESMClass;
import org.jsmpp.bean.GeneralDataCoding;
import org.jsmpp.bean.NumberingPlanIndicator;
import org.jsmpp.bean.RegisteredDelivery;
import org.jsmpp.bean.SMSCDeliveryReceipt;
import org.jsmpp.bean.TypeOfNumber;
import org.jsmpp.session.BindParameter;
import org.jsmpp.session.SMPPSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Properties;

public class SmsNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(SmsNotificationService.class);
    private final Properties config;
    private final boolean emulatorMode;

    public SmsNotificationService() {
        this.config = AppConfig.loadProperties("sms.properties");
        this.emulatorMode = !"smpp".equalsIgnoreCase(config.getProperty("sms.mode", "emulator"));
    }

    public void sendCode(String destination, String code) {
        if (emulatorMode) {
            writeEmulatorMessage(destination, code);
            return;
        }
        SMPPSession session = new SMPPSession();
        try {
            String host = config.getProperty("smpp.host", "localhost");
            int port = Integer.parseInt(config.getProperty("smpp.port", "2775"));
            String systemId = config.getProperty("smpp.system_id", "smppclient1");
            String password = config.getProperty("smpp.password", "password");
            String systemType = config.getProperty("smpp.system_type", "OTP");
            String sourceAddress = config.getProperty("smpp.source_addr", "OTPService");
            BindParameter bindParameter = new BindParameter(
                    BindType.BIND_TX,
                    systemId,
                    password,
                    systemType,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    sourceAddress
            );

            session.connectAndBind(host, port, bindParameter);
            session.submitShortMessage(
                    systemType,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    sourceAddress,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    destination,
                    new ESMClass(),
                    (byte) 0,
                    (byte) 1,
                    null,
                    null,
                    new RegisteredDelivery(SMSCDeliveryReceipt.DEFAULT),
                    (byte) 0,
                    new GeneralDataCoding(Alphabet.ALPHA_DEFAULT),
                    (byte) 0,
                    ("Your code: " + code).getBytes(StandardCharsets.UTF_8)
            );
            logger.info("SMS OTP sent to {}", destination);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to send SMS through SMPP", e);
        } finally {
            session.unbindAndClose();
        }
    }

    private void writeEmulatorMessage(String destination, String code) {
        try {
            String line = "%s SMS %s code=%s%n".formatted(LocalDateTime.now(), destination, code);
            Files.writeString(Path.of("otp-sms-emulator.log"), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            logger.info("SMS emulator wrote OTP for {}", destination);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write SMS emulator message", e);
        }
    }
}
