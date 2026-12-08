package com.secureshare.api.controller;

import com.secureshare.api.dto.*;
import com.secureshare.api.entity.FileMetadata;
import com.secureshare.api.entity.User;
import com.secureshare.api.repository.UserRepository;
import com.secureshare.api.service.FileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;
    private final UserRepository userRepository;

    public FileController(FileService fileService, UserRepository userRepository) {
        this.fileService = fileService;
        this.userRepository = userRepository;
    }

    @PostMapping("/upload-url")
    public ResponseEntity<?> initiateUpload(
            @Valid @RequestBody InitUploadRequest request,
            @AuthenticationPrincipal String username) {
        try {
            InitUploadResponse response = fileService.initiateUpload(request, username);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}/download-url")
    public ResponseEntity<?> getDownloadUrl(@PathVariable String id, Principal principal) {
        return handleDownloadRequest(id, null, principal);
    }

    @PostMapping("/{id}/download-url")
    public ResponseEntity<?> getProtectedDownloadUrl(
            @PathVariable String id,
            @RequestBody(required = false) DownloadRequest request,
            Principal principal) {
        String password = (request != null) ? request.password() : null;
        return handleDownloadRequest(id, password, principal);
    }

    private ResponseEntity<?> handleDownloadRequest(String id, String password, Principal principal) {
        String username = (principal != null) ? principal.getName() : null;
        try {
            DownloadUrlResponse response = fileService.generateDownloadUrl(id, username, password);
            return ResponseEntity.ok(response);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{fileId}/request-access")
    public ResponseEntity<?> requestAccess(@PathVariable String fileId, @AuthenticationPrincipal String username) {
        try {
            fileService.requestAccess(fileId, username);
            return ResponseEntity.ok(Map.of("message", "Prośba o dostęp została wysłana."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{fileId}/grant-access/{targetUserId}")
    public ResponseEntity<?> grantAccess(
            @PathVariable String fileId,
            @PathVariable String targetUserId,
            @AuthenticationPrincipal String ownerUsername) {
        try {
            fileService.grantAccess(fileId, targetUserId, ownerUsername);
            return ResponseEntity.ok(Map.of("message", "Dostęp został przyznany."));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{fileId}")
    public ResponseEntity<?> deleteMyFile(@PathVariable String fileId, @AuthenticationPrincipal String username) {
        FileMetadata metadata = fileService.getMetadata(fileId);
        if (!metadata.getOwner().getUsername().equals(username)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Nie jesteś właścicielem tego pliku."));
        }
        fileService.deleteFile(fileId);
        return ResponseEntity.ok(Map.of("message", "Plik został usunięty."));
    }

    @GetMapping("/my-files")
    public ResponseEntity<List<FileResponse>> getMyFiles(Principal principal) {
        return ResponseEntity.ok(fileService.getAllFilesByOwner(principal.getName()));
    }

    @GetMapping("/search/{username}")
    public ResponseEntity<?> searchUser(@PathVariable String username) {
        Optional<User> userOpt = userRepository.findByUsername(username);
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Nie znaleziono użytkownika."));
        }
        User user = userOpt.get();
        return ResponseEntity.ok(new UserPublicDto(user.getId(), user.getUsername()));
    }

    @GetMapping("/{username}/files")
    public ResponseEntity<List<FileResponse>> getUserPublicFiles(@PathVariable String username) {
        if (!userRepository.existsByUsername(username)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(fileService.getPublicFilesByOwner(username));
    }

    @GetMapping("/public")
    public ResponseEntity<List<FileResponse>> getPublicFiles() {
        return ResponseEntity.ok(fileService.getAllPublicFiles());
    }

    @GetMapping("/shared-with-me")
    public ResponseEntity<List<FileResponse>> getSharedWithMe(Principal principal) {
        return ResponseEntity.ok(fileService.getFilesSharedWithMe(principal.getName()));
    }

    @GetMapping("/pending-requests")
    public ResponseEntity<List<PermissionRequestResponse>> getPendingRequests(Principal principal) {
        return ResponseEntity.ok(fileService.getPendingRequestsForMyFiles(principal.getName()));
    }
}