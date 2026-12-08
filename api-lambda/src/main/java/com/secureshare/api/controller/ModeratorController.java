package com.secureshare.api.controller;

import com.secureshare.api.dto.FileResponse;
import com.secureshare.api.service.FileService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/moderator")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public class ModeratorController {

    private final FileService fileService;

    public ModeratorController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping("/files")
    public ResponseEntity<List<FileResponse>> getAllSystemFiles() {
        return ResponseEntity.ok(fileService.getAllFilesForModeration());
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<?> deleteFileAsModerator(@PathVariable String fileId) {
        fileService.deleteFile(fileId);
        return ResponseEntity.ok(Map.of("message", "Plik został usunięty przez moderatora."));
    }
}