package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

import com.digitalasset.product_service.entity.FileStatus;

@Repository
public interface FileRepository extends JpaRepository<FileEntity, UUID> {
    List<FileEntity> findByProductIdAndStatus(UUID productId, FileStatus status);

    java.util.Optional<FileEntity> findByUuidAndStatus(UUID uuid, FileStatus status);

    List<FileEntity> findByProductIdAndFileTypeAndSecurityStatusAndStatus(
            UUID productId,
            String fileType,
            String securityStatus,
            FileStatus status
    );

    List<FileEntity> findByProductIdAndFileTypeAndStatus(
            UUID productId,
            String fileType,
            FileStatus status
    );

}
