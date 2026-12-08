package com.secureshare.api.repository;

import com.secureshare.api.entity.FilePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FilePermissionRepository extends JpaRepository<FilePermission, String> {
    boolean existsByFileIdAndUserIdAndGranted(String fileId, String userId, boolean granted);
    Optional<FilePermission> findByFileIdAndUserId(String fileId, String userId);
    void deleteByFileId(String fileId);
    List<FilePermission> findAllByUserUsernameAndGrantedTrue(String username);
    List<FilePermission> findAllByFileOwnerUsernameAndGrantedFalse(String ownerUsername);
}