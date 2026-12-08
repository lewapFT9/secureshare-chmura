package com.secureshare.api.repository;

import com.secureshare.api.entity.AccessLevel;
import com.secureshare.api.entity.FileMetadata;
import com.secureshare.api.entity.FileStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepository extends JpaRepository<FileMetadata, String> {
    Optional<FileMetadata> findByStoredFilename(String storedFilename);
    List<FileMetadata> findAllByOwnerUsername(String username);
    List<FileMetadata> findAllByOwnerUsernameAndIsPublicTrueAndStatus(String username, FileStatus status);
    List<FileMetadata> findAllByIsPublicTrueAndAccessLevelAndStatus(AccessLevel accessLevel, FileStatus status);
}