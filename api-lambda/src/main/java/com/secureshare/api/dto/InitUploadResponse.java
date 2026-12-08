package com.secureshare.api.dto;

public record InitUploadResponse(
        String fileId,
        String storedFilename,
        String uploadUrl,
        int expiresInMinutes
) {}