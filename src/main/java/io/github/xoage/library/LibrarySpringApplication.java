package io.github.xoage.library;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@OpenAPIDefinition(info = @Info(
        title = "Домашняя библиотека API",
        version = "1.0",
        description = "REST API для учёта книг и авторов"))

@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Токен из POST /auth/login. Вставляйте только сам токен, без слова Bearer")

@SpringBootApplication
public class LibrarySpringApplication {
    //Создание всех бинов: пул, JdbcTemplate, DAO, сервис, меню. -> проверка миграций ->
    // -> Spring ищет все бины в меню, которые реализую CommandLineRunner -> Spring закрывает пул..
    public static void main(String[] args) {
        SpringApplication.run(LibrarySpringApplication.class, args);
    }
}
