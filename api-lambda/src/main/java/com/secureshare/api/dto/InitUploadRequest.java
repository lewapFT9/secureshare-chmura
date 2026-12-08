package com.secureshare.api.dto;

import com.secureshare.api.entity.AccessLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record InitUploadRequest(
        @NotBlank String originalFilename,
        @NotBlank String contentType,
        @Positive long size,
        AccessLevel accessLevel,
        boolean isPublic,
        String password,
        Integer expirationHours
) {}