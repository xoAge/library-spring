package io.github.xoage.library.service;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("неверное имя пользователя или пароль");
    }
}