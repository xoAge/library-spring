package io.github.xoage.library.security;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;
import io.github.xoage.library.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/// Создаёт первого администратора из ADMIN_USERNAME и ADMIN_PASSWORD.
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminInitializer(UserRepository users, PasswordEncoder encoder,
                            @Value("${app.admin.username:}") String username,
                            @Value("${app.admin.password:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank()) {
            log.warn("ADMIN_USERNAME / ADMIN_PASSWORD не заданы: администратор не создан");
            return;
        }
        if (password.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD должен быть не короче 8 символов");
        }
        if (users.existsByUsername(username)) {
            log.info("Пользователь '{}' уже есть, администратор не создаётся", username);
            return;
        }
        users.save(new AppUser(null, username, encoder.encode(password), Role.ADMIN));
        log.info("Создан администратор '{}'", username);
    }
}
