package org.example.service;

import org.example.dao.UserDao;
import org.example.model.AuthenticatedUser;
import org.example.model.Role;
import org.example.model.User;
import org.example.security.PasswordHasher;
import org.example.security.TokenService;

public class AuthService {
    private final UserDao userDao;
    private final TokenService tokenService;
    private final PasswordHasher passwordHasher = new PasswordHasher();

    public AuthService(UserDao userDao, TokenService tokenService) {
        this.userDao = userDao;
        this.tokenService = tokenService;
    }

    public User register(String login, String password, Role role) {
        validateCredentials(login, password);
        if (role == Role.ADMIN && userDao.adminExists()) {
            throw new ServiceException(409, "Administrator already exists");
        }
        if (userDao.findByLogin(login).isPresent()) {
            throw new ServiceException(409, "Login is already taken");
        }
        return userDao.create(login, passwordHasher.hash(password), role);
    }

    public LoginResult login(String login, String password) {
        User user = userDao.findByLogin(login)
                .orElseThrow(() -> new ServiceException(401, "Invalid login or password"));
        if (!passwordHasher.matches(password, user.passwordHash())) {
            throw new ServiceException(401, "Invalid login or password");
        }
        AuthenticatedUser authenticatedUser = new AuthenticatedUser(user.id(), user.login(), user.role());
        return new LoginResult(tokenService.issueToken(authenticatedUser), tokenService.ttlSeconds());
    }

    private void validateCredentials(String login, String password) {
        if (login == null || login.isBlank() || login.length() > 100) {
            throw new ServiceException(400, "Login must be 1..100 characters");
        }
        if (password == null || password.length() < 6) {
            throw new ServiceException(400, "Password must contain at least 6 characters");
        }
    }

    public record LoginResult(String token, long expiresInSeconds) {
    }
}
