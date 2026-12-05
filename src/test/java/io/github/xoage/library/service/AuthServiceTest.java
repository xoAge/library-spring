package io.github.xoage.library.service;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;
import io.github.xoage.library.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository users;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder);
    }

    @Test
    void register_createsUserRole_andStoresHashNotPassword() {
        when(users.existsByUsername("anna")).thenReturn(false);
        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        AppUser saved = service.register("anna", "password123");

        assertEquals(Role.USER, saved.role());
        assertNotEquals("password123", saved.passwordHash());
        assertTrue(encoder.matches("password123", saved.passwordHash()));
    }

    @Test
    void register_throws_whenUsernameTaken() {
        when(users.existsByUsername("anna")).thenReturn(true);

        assertThrows(UsernameTakenException.class, () -> service.register("anna", "password123"));
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void register_throws_whenDatabaseRejectsDuplicate() {
        when(users.existsByUsername("anna")).thenReturn(false);
        when(users.saveAndFlush(any(AppUser.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThrows(UsernameTakenException.class, () -> service.register("anna", "password123"));
    }

    @Test
    void login_returnsUser_whenPasswordCorrect() {
        AppUser user = new AppUser(1, "anna", encoder.encode("password123"), Role.USER);
        when(users.findByUsername("anna")).thenReturn(Optional.of(user));

        assertSame(user, service.login("anna", "password123"));
    }

    @Test
    void login_throws_whenPasswordWrong() {
        AppUser user = new AppUser(1, "anna", encoder.encode("password123"), Role.USER);
        when(users.findByUsername("anna")).thenReturn(Optional.of(user));

        assertThrows(InvalidCredentialsException.class, () -> service.login("anna", "wrong-password"));
    }

    @Test
    void login_throws_whenUserUnknown() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> service.login("ghost", "password123"));
    }
}