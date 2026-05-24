package org.example.api;

import com.sun.net.httpserver.HttpExchange;
import org.example.model.AuthenticatedUser;
import org.example.model.DeliveryChannel;
import org.example.model.Role;
import org.example.security.TokenService;
import org.example.service.OtpService;
import org.example.service.ServiceException;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class OtpHandler extends BaseHandler {
    private final OtpService otpService;
    private final TokenService tokenService;

    public OtpHandler(OtpService otpService, TokenService tokenService) {
        this.otpService = otpService;
        this.tokenService = tokenService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            AuthenticatedUser user = requireAuth(exchange, tokenService, null);
            if (user.role() == Role.ADMIN) {
                throw new ServiceException(403, "Admin users cannot use user OTP API");
            }
            String path = exchange.getRequestURI().getPath();
            if (methodIs(exchange, "POST") && "/api/otp/generate".equals(path)) {
                generate(exchange, user);
            } else if (methodIs(exchange, "POST") && "/api/otp/validate".equals(path)) {
                validate(exchange, user);
            } else {
                sendError(exchange, 404, "Endpoint not found");
            }
        } catch (Exception e) {
            handleException(exchange, e);
        }
    }

    private void generate(HttpExchange exchange, AuthenticatedUser user) throws IOException {
        GenerateRequest request = readBody(exchange, GenerateRequest.class);
        EnumMap<DeliveryChannel, String> destinations = new EnumMap<>(DeliveryChannel.class);
        if (request.destinations() != null) {
            request.destinations().forEach((key, value) -> destinations.put(parseChannel(key), value));
        }
        OtpService.GenerateResult result = otpService.generate(
                user,
                request.operationId(),
                request.channels(),
                destinations
        );
        sendJson(exchange, 201, result);
    }

    private void validate(HttpExchange exchange, AuthenticatedUser user) throws IOException {
        ValidateRequest request = readBody(exchange, ValidateRequest.class);
        sendJson(exchange, 200, otpService.validate(user, request.operationId(), request.code()));
    }

    private DeliveryChannel parseChannel(String value) {
        try {
            return DeliveryChannel.valueOf(value);
        } catch (Exception e) {
            throw new ServiceException(400, "Unknown delivery channel: " + value);
        }
    }

    private record GenerateRequest(String operationId, List<DeliveryChannel> channels, Map<String, String> destinations) {
    }

    private record ValidateRequest(String operationId, String code) {
    }
}
