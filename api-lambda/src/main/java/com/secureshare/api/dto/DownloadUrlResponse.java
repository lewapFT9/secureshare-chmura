package com.secureshare.api.dto;

public record DownloadUrlResponse(
        String fileId,
        String originalFilename,
        String downloadUrl,
        int expiresInMinutes
) {}