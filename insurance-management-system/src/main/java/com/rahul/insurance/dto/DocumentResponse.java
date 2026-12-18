package com.rahul.insurance.dto;

import java.time.LocalDateTime;

public record DocumentResponse(
    Long id, String fileName, String contentType, long sizeBytes,
    String sha256, String uploadedBy, LocalDateTime uploadedAt
) {}
