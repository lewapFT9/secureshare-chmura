package com.secureshare.api.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class FileValidator {

    private static final long MAX_FILE_SIZE = 50L * 1024 * 1024; // 50 MB

    private static final List<String> ALLOWED_MIME_TYPES = List.of(
            "application/pdf",
            "text/plain",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "image/jpeg",
            "image/png",
            "image/gif",
            "audio/mpeg",
            "audio/wav",
            "video/mp4",
            "video/webm"
    );

    private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
            ".exe", ".bat", ".sh", ".php", ".js", ".cmd", ".ps1", ".jar"
    );

    public void validateMetadata(String originalFilename, String contentType, long fileSize) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("Nazwa pliku nie może być pusta.");
        }

        String lowerName = originalFilename.toLowerCase();
        for (String blockedExt : BLOCKED_EXTENSIONS) {
            if (lowerName.endsWith(blockedExt)) {
                throw new IllegalArgumentException("Zabronione rozszerzenie pliku: " + blockedExt);
            }
        }

        if (fileSize <= 0 || fileSize > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Rozmiar pliku musi mieścić się w przedziale od 1 B do 50 MB.");
        }

        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Niedozwolony typ MIME pliku: " + contentType);
        }
    }
}