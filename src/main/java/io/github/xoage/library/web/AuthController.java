package io.github.xoage.library.web;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.security.JwtService;
import io.github.xoage.library.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Аутентификация", description = "Регистрация и вход")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @Operation(summary = "Регистрация", description = "Создаёт пользователя с ролью USER")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(authService.register(request.username(), request.password()));
    }

    @Operation(summary = "Вход", description = "Возвращает JWT. Передавайте его в заголовке Authorization: Bearer <токен>")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = authService.login(request.username(), request.password());
        return new TokenResponse(jwtService.issue(user), "Bearer", jwtService.ttlSeconds());
    }
}