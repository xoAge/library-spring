package io.github.xoage.library.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/// То, что клиент присылает для регистрации.
public record RegisterRequest(
        @NotBlank(message = "имя пользователя не должно быть пустым")
        @Pattern(regexp = "^[A-Za-z0-9_.-]{3,50}$",
                message = "имя: 3-50 символов, латиница, цифры, _ . -")
        String username,

        @NotBlank(message = "пароль не должен быть пустым")
        @Size(min = 8, max = 72, message = "пароль от 8 до 72 символов")
        String password
) {

    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + "]";
    }
}
