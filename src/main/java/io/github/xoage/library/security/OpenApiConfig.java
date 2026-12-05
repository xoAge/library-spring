package io.github.xoage.library.security;

import io.github.xoage.library.web.AuthController;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;

@Configuration
public class OpenApiConfig {

    /// Показывает в Swagger замок у всех методов, кроме GET и /auth/**. Совпадает с правилами SecurityConfig.
    @Bean
    OperationCustomizer securityForWrites() {
        return (operation, handlerMethod) -> {
            boolean isGet = handlerMethod.hasMethodAnnotation(GetMapping.class);
            boolean isAuth = handlerMethod.getBeanType() == AuthController.class;
            if (!isGet && !isAuth) {
                operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
            }
            return operation;
        };
    }
}