package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FileRepository extends JpaRepository<FileEntity, UUID> {
    List<FileEntity> findByProductId(UUID productId);
    java.util.Optional<FileEntity> findByUuid(UUID uuid);

}
