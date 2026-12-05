package io.github.xoage.library.web;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}