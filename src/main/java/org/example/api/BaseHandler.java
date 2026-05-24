package org.example.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.example.model.AuthenticatedUser;
import org.example.model.Role;
import org.example.security.TokenService;
import org.example.service.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

abstract class BaseHandler implements HttpHandler {
    private static final Logger logger = LoggerFactory.getLogger(BaseHandler.class);
    protected static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule());

    protected <T> T readBody(HttpExchange exchange, Class<T> type) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return JSON.readValue(inputStream, type);
        }
    }

    protected Map<String, Object> readMap(HttpExchange exchange) throws IOException {
        try (InputStream inputStream = exchange.getRequestBody()) {
            return JSON.readValue(inputStream, new TypeReference<>() {
            });
        }
    }

    protected void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] response = JSON.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, response.length);
        try (OutputStream outputStream = exchange.getResponseBody()) {
            outputStream.write(response);
        }
    }

    protected void sendEmpty(HttpExchange exchange, int statusCode) throws IOException {
        exchange.sendResponseHeaders(statusCode, -1);
    }

    protected void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        sendJson(exchange, statusCode, Map.of("error", message));
    }

    protected void handleException(HttpExchange exchange, Exception e) throws IOException {
        if (e instanceof ServiceException serviceException) {
            sendError(exchange, serviceException.statusCode(), serviceException.getMessage());
            return;
        }
        if (e instanceof JsonProcessingException) {
            sendError(exchange, 400, "Invalid JSON request body");
            return;
        }
        logger.error("Unhandled API error", e);
        sendError(exchange, 500, "Internal server error");
    }

    protected AuthenticatedUser requireAuth(HttpExchange exchange, TokenService tokenService, Role requiredRole) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new ServiceException(401, "Missing bearer token");
        }
        Optional<AuthenticatedUser> user = tokenService.parse(authHeader.substring("Bearer ".length()).trim());
        AuthenticatedUser authenticatedUser = user.orElseThrow(() -> new ServiceException(401, "Invalid or expired token"));
        if (requiredRole != null && authenticatedUser.role() != requiredRole) {
            throw new ServiceException(403, "Access denied");
        }
        return authenticatedUser;
    }

    protected boolean methodIs(HttpExchange exchange, String method) {
        return exchange.getRequestMethod().equalsIgnoreCase(method);
    }

    protected String bodyAsString(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }
}
