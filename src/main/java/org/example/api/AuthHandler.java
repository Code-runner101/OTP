package org.example.api;

import com.sun.net.httpserver.HttpExchange;
import org.example.model.Role;
import org.example.model.User;
import org.example.service.AuthService;

import java.io.IOException;
import java.util.Map;

public class AuthHandler extends BaseHandler {
    private final AuthService authService;

    public AuthHandler(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (methodIs(exchange, "POST") && "/api/auth/register".equals(path)) {
                register(exchange);
            } else if (methodIs(exchange, "POST") && "/api/auth/login".equals(path)) {
                login(exchange);
            } else {
                sendError(exchange, 404, "Endpoint not found");
            }
        } catch (Exception e) {
            handleException(exchange, e);
        }
    }

    private void register(HttpExchange exchange) throws IOException {
        RegisterRequest request = readBody(exchange, RegisterRequest.class);
        Role role = request.role() == null ? Role.USER : request.role();
        User user = authService.register(request.login(), request.password(), role);
        sendJson(exchange, 201, Map.of(
                "id", user.id(),
                "login", user.login(),
                "role", user.role()
        ));
    }

    private void login(HttpExchange exchange) throws IOException {
        LoginRequest request = readBody(exchange, LoginRequest.class);
        AuthService.LoginResult result = authService.login(request.login(), request.password());
        sendJson(exchange, 200, result);
    }

    private record RegisterRequest(String login, String password, Role role) {
    }

    private record LoginRequest(String login, String password) {
    }
}
