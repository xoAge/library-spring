package io.github.xoage.library.service;

public class UsernameTakenException extends RuntimeException {
    public UsernameTakenException() {
        super("имя пользователя уже занято");
    }
}