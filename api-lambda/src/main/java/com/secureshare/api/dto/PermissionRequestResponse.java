package com.secureshare.api.dto;

public record PermissionRequestResponse(
        String permissionId,
        String fileId,
        String originalFilename,
        String requesterUsername
) {}