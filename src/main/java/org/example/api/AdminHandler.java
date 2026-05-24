package org.example.api;

import com.sun.net.httpserver.HttpExchange;
import org.example.model.Role;
import org.example.model.User;
import org.example.security.TokenService;
import org.example.service.AdminService;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class AdminHandler extends BaseHandler {
    private final AdminService adminService;
    private final TokenService tokenService;

    public AdminHandler(AdminService adminService, TokenService tokenService) {
        this.adminService = adminService;
        this.tokenService = tokenService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            requireAuth(exchange, tokenService, Role.ADMIN);
            String path = exchange.getRequestURI().getPath();
            if (methodIs(exchange, "PUT") && "/api/admin/otp-config".equals(path)) {
                updateConfig(exchange);
            } else if (methodIs(exchange, "GET") && "/api/admin/users".equals(path)) {
                listUsers(exchange);
            } else if (methodIs(exchange, "DELETE") && path.startsWith("/api/admin/users/")) {
                deleteUser(exchange, path);
            } else {
                sendError(exchange, 404, "Endpoint not found");
            }
        } catch (Exception e) {
            handleException(exchange, e);
        }
    }

    private void updateConfig(HttpExchange exchange) throws IOException {
        ConfigRequest request = readBody(exchange, ConfigRequest.class);
        sendJson(exchange, 200, adminService.updateOtpConfig(request.codeLength(), request.ttlSeconds()));
    }

    private void listUsers(HttpExchange exchange) throws IOException {
        List<Map<String, Object>> users = adminService.listUsers().stream()
                .map(this::publicUser)
                .toList();
        sendJson(exchange, 200, Map.of("users", users));
    }

    private void deleteUser(HttpExchange exchange, String path) throws IOException {
        long id;
        try {
            id = Long.parseLong(path.substring("/api/admin/users/".length()));
        } catch (NumberFormatException e) {
            throw new org.example.service.ServiceException(400, "User id must be a number");
        }
        adminService.deleteUser(id);
        sendEmpty(exchange, 204);
    }

    private Map<String, Object> publicUser(User user) {
        return Map.of(
                "id", user.id(),
                "login", user.login(),
                "role", user.role(),
                "createdAt", user.createdAt()
        );
    }

    private record ConfigRequest(int codeLength, long ttlSeconds) {
    }
}
