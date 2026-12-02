package com.stockflow.security;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, AppRole role) {
}
