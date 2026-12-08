package com.secureshare.api.service;

import com.secureshare.api.dto.*;
import com.secureshare.api.entity.*;
import com.secureshare.api.repository.FilePermissionRepository;
import com.secureshare.api.repository.FileRepository;
import com.secureshare.api.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class FileService {

    private final FileRepository fileRepository;
    private final FilePermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final S3StorageService s3StorageService;
    private final FileValidator fileValidator;
    private final PasswordEncoder passwordEncoder;

    public FileService(FileRepository fileRepository,
                       FilePermissionRepository permissionRepository,
                       UserRepository userRepository,
                       S3StorageService s3StorageService,
                       FileValidator fileValidator,
                       PasswordEncoder passwordEncoder) {
        this.fileRepository = fileRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
        this.s3StorageService = s3StorageService;
        this.fileValidator = fileValidator;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public InitUploadResponse initiateUpload(InitUploadRequest request, String username) {
        fileValidator.validateMetadata(request.originalFilename(), request.contentType(), request.size());

        User owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika: " + username));

        String extension = extractExtension(request.originalFilename());
        String storedFilename = UUID.randomUUID() + extension;

        FileMetadata metadata = new FileMetadata();
        metadata.setOriginalFilename(request.originalFilename());
        metadata.setStoredFilename(storedFilename);
        metadata.setSize(request.size());
        metadata.setContentType(request.contentType());
        metadata.setOwner(owner);
        metadata.setAccessLevel(request.accessLevel() != null ? request.accessLevel() : AccessLevel.PUBLIC);
        metadata.setPublic(request.isPublic());
        metadata.setStatus(FileStatus.PENDING_UPLOAD);

        if (request.password() != null && !request.password().isBlank()) {
            metadata.setPasswordHash(passwordEncoder.encode(request.password()));
        }

        if (request.expirationHours() != null && request.expirationHours() > 0) {
            metadata.setExpiresAt(LocalDateTime.now().plusHours(request.expirationHours()));
        }

        FileMetadata saved = fileRepository.save(metadata);
        String presignedPutUrl = s3StorageService.generateUploadPresignedUrl(
                storedFilename, request.contentType(), request.size()
        );

        return new InitUploadResponse(
                saved.getId(),
                storedFilename,
                presignedPutUrl,
                s3StorageService.getExpirationMinutes()
        );
    }

    public DownloadUrlResponse generateDownloadUrl(String fileId, String currentUsername, String rawPassword) {
        FileMetadata metadata = fileRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono pliku."));

        if (metadata.getStatus() == FileStatus.INFECTED) {
            throw new SecurityException("Plik został zablokowany przez skaner antywirusowy (wykryto malware).");
        }
        if (metadata.getStatus() != FileStatus.CLEAN) {
            throw new IllegalStateException("Plik nie jest jeszcze gotowy do pobrania. Aktualny status: " + metadata.getStatus());
        }

        if (metadata.getExpiresAt() != null && LocalDateTime.now().isAfter(metadata.getExpiresAt())) {
            throw new IllegalStateException("Link udostępniania tego pliku wygasł.");
        }

        boolean isOwner = currentUsername != null && metadata.getOwner().getUsername().equals(currentUsername);
        User currentUser = (currentUsername != null)
                ? userRepository.findByUsername(currentUsername).orElse(null)
                : null;
        boolean isPrivileged = currentUser != null
                && (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.MODERATOR);

        if (!isOwner && !isPrivileged) {
            validateAccessRights(metadata, currentUser);
            validateFilePassword(metadata, rawPassword);
        }

        String presignedGetUrl = s3StorageService.generateDownloadPresignedUrl(
                metadata.getStoredFilename(),
                metadata.getOriginalFilename(),
                metadata.getContentType()
        );

        return new DownloadUrlResponse(
                metadata.getId(),
                metadata.getOriginalFilename(),
                presignedGetUrl,
                s3StorageService.getExpirationMinutes()
        );
    }

    private void validateAccessRights(FileMetadata metadata, User currentUser) {
        if (metadata.getAccessLevel() == AccessLevel.PUBLIC) {
            return;
        }
        if (currentUser == null) {
            throw new SecurityException("Musisz się zalogować, aby pobrać ten plik.");
        }
        if (metadata.getAccessLevel() == AccessLevel.REGISTERED_ONLY) {
            return;
        }
        if (metadata.getAccessLevel() == AccessLevel.PRIVATE_REQUEST) {
            boolean hasPermission = permissionRepository.existsByFileIdAndUserIdAndGranted(
                    metadata.getId(), currentUser.getId(), true
            );
            if (!hasPermission) {
                throw new SecurityException("Brak zatwierdzonego dostępu od właściciela pliku.");
            }
        }
    }

    private void validateFilePassword(FileMetadata metadata, String rawPassword) {
        if (metadata.getPasswordHash() != null) {
            if (rawPassword == null || !passwordEncoder.matches(rawPassword, metadata.getPasswordHash())) {
                throw new SecurityException("Wymagane poprawne hasło dostępu do pliku.");
            }
        }
    }

    public FileMetadata getMetadata(String fileId) {
        return fileRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono pliku o ID: " + fileId));
    }

    public void requestAccess(String fileId, String username) {
        FileMetadata file = getMetadata(fileId);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika."));

        if (permissionRepository.findByFileIdAndUserId(fileId, user.getId()).isPresent()) {
            throw new IllegalArgumentException("Prośba o dostęp do tego pliku została już wysłana.");
        }

        permissionRepository.save(new FilePermission(file, user, false));
    }

    public void grantAccess(String fileId, String targetUserId, String ownerUsername) {
        FileMetadata file = getMetadata(fileId);
        if (!file.getOwner().getUsername().equals(ownerUsername)) {
            throw new SecurityException("Nie jesteś właścicielem tego pliku.");
        }

        FilePermission permission = permissionRepository.findByFileIdAndUserId(fileId, targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono prośby o dostęp."));

        permission.setGranted(true);
        permissionRepository.save(permission);
    }

    @Transactional
    public void deleteFile(String fileId) {
        FileMetadata metadata = getMetadata(fileId);
        s3StorageService.deleteFileFromAllBuckets(metadata.getStoredFilename());
        permissionRepository.deleteByFileId(fileId);
        fileRepository.delete(metadata);
    }

    public List<FileResponse> getAllFilesByOwner(String username) {
        return fileRepository.findAllByOwnerUsername(username).stream()
                .map(this::toFileResponse)
                .toList();
    }

    public List<FileResponse> getPublicFilesByOwner(String username) {
        return fileRepository.findAllByOwnerUsernameAndIsPublicTrueAndStatus(username, FileStatus.CLEAN).stream()
                .map(this::toFileResponse)
                .toList();
    }

    public List<FileResponse> getAllPublicFiles() {
        return fileRepository.findAllByIsPublicTrueAndAccessLevelAndStatus(AccessLevel.PUBLIC, FileStatus.CLEAN).stream()
                .map(this::toFileResponse)
                .toList();
    }

    public List<FileResponse> getAllFilesForModeration() {
        return fileRepository.findAll().stream()
                .map(this::toFileResponse)
                .toList();
    }

    public List<FileResponse> getFilesSharedWithMe(String username) {
        return permissionRepository.findAllByUserUsernameAndGrantedTrue(username).stream()
                .map(FilePermission::getFile)
                .filter(file -> file.getStatus() == FileStatus.CLEAN)
                .map(this::toFileResponse)
                .toList();
    }

    public List<PermissionRequestResponse> getPendingRequestsForMyFiles(String ownerUsername) {
        return permissionRepository.findAllByFileOwnerUsernameAndGrantedFalse(ownerUsername).stream()
                .map(p -> new PermissionRequestResponse(
                        p.getId(),
                        p.getFile().getId(),
                        p.getFile().getOriginalFilename(),
                        p.getUser().getUsername()
                ))
                .toList();
    }

    private FileResponse toFileResponse(FileMetadata file) {
        return new FileResponse(
                file.getId(),
                file.getOriginalFilename(),
                file.getOwner().getUsername(),
                file.getStatus(),
                file.getAccessLevel(),
                file.getPasswordHash() != null,
                file.getExpiresAt()
        );
    }

    private String extractExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        return (dotIndex >= 0) ? filename.substring(dotIndex).toLowerCase() : "";
    }
}