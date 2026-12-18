package com.rahul.insurance.dto;

public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserResponse user) {}
