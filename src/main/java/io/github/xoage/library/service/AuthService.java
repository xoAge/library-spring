package io.github.xoage.library.service;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;
import io.github.xoage.library.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("dummy-password");
    }

    /// Новый пользователь всегда получает роль USER.
    public AppUser register(String username, String password) {
        if (users.existsByUsername(username)) {
            throw new UsernameTakenException();
        }
        try {
            return users.saveAndFlush(new AppUser(null, username, encoder.encode(password), Role.USER));
        } catch (DataIntegrityViolationException e) {
            throw new UsernameTakenException();
        }
    }

    /// Проверяет пароль. Для неизвестного имени и неверного пароля ошибка одна и та же.
    public AppUser login(String username, String password) {
        AppUser user = users.findByUsername(username).orElse(null);
        boolean passwordOk = encoder.matches(password, user != null ? user.passwordHash() : dummyHash);
        if (user == null || !passwordOk) {
            throw new InvalidCredentialsException();
        }
        return user;
    }
}