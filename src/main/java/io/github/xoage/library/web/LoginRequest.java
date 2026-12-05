package io.github.xoage.library.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/// То, что клиент присылает для входа.
public record LoginRequest(
        @NotBlank(message = "имя пользователя не должно быть пустым")
        @Size(max = 50, message = "имя до 50 символов")
        String username,

        @NotBlank(message = "пароль не должен быть пустым")
        @Size(max = 72, message = "пароль до 72 символов")
        String password
) {
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}