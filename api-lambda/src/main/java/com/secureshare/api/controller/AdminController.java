// AdminController.java
package com.secureshare.api.controller;

import com.secureshare.api.dto.RoleUpdateRequest;
import com.secureshare.api.dto.UserResponse;
import com.secureshare.api.entity.User;
import com.secureshare.api.repository.UserRepository;
import com.secureshare.api.service.FileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserRepository userRepository;
    private final FileService fileService;

    public AdminController(UserRepository userRepository, FileService fileService) {
        this.userRepository = userRepository;
        this.fileService = fileService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<UserResponse> users = userRepository.findAll().stream()
                .map(user -> new UserResponse(user.getId(), user.getUsername(), user.getRole()))
                .toList();
        return ResponseEntity.ok(users);
    }

    @PutMapping("/users/{userId}/role")
    public ResponseEntity<?> changeUserRole(
            @PathVariable String userId,
            @Valid @RequestBody RoleUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika."));
        user.setRole(request.newRole());
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("message", "Rola użytkownika " + user.getUsername() + " zmieniona na: " + request.newRole()));
    }

    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<?> deleteFileAsAdmin(@PathVariable String fileId) {
        fileService.deleteFile(fileId);
        return ResponseEntity.ok(Map.of("message", "Plik został usunięty przez administratora."));
    }
}