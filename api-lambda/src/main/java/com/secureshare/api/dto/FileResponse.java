package com.secureshare.api.dto;

import com.secureshare.api.entity.AccessLevel;
import com.secureshare.api.entity.FileStatus;
import java.time.LocalDateTime;

public record FileResponse(
        String id,
        String originalFilename,
        String ownerUsername,
        FileStatus status,
        AccessLevel accessLevel,
        boolean passwordProtected,
        LocalDateTime expiresAt
) {}