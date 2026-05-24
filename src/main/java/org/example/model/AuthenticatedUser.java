package org.example.model;

public record AuthenticatedUser(long id, String login, Role role) {
}
