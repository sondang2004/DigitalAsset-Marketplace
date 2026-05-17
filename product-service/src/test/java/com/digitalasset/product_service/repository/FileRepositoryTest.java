package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class FileRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private FileRepository fileRepository;

    private Product product;
    private FileEntity filePreview;
    private FileEntity fileSource;

    @BeforeEach
    void setUp() {
        // Tạo category
        Category category = new Category();
        category.setName("Test Cat");
        entityManager.persist(category);

        // Tạo product
        product = Product.builder()
                .sellerId(UUID.randomUUID())
                .category(category)
                .title("Test Product")
                .description("Desc")
                .price(new java.math.BigDecimal("10.0"))
                .status(ProductStatus.APPROVED)
                .build();
        entityManager.persist(product);

        // Tạo file preview
        filePreview = FileEntity.builder()
                .uuid(UUID.randomUUID())
                .product(product)
                .fileType("PREVIEW")
                .securityStatus(FileSecurityStatus.CLEAN.name())
                .status(FileStatus.ACTIVE)
                .originalFilename("preview.jpg")
                .storedFilename("stored_preview.jpg")
                .contentType("image/jpeg")
                .fileSize(1024L)
                .build();
        entityManager.persist(filePreview);

        // Tạo file source
        fileSource = FileEntity.builder()
                .uuid(UUID.randomUUID())
                .product(product)
                .fileType("SOURCE")
                .securityStatus(FileSecurityStatus.SCANNING.name())
                .status(FileStatus.ACTIVE)
                .originalFilename("source.zip")
                .storedFilename("stored_source.zip")
                .contentType("application/zip")
                .fileSize(2048L)
                .build();
        entityManager.persist(fileSource);

        entityManager.flush();
    }

    @Test
    void findByProductIdAndStatus_ReturnsActiveFiles() {
        List<FileEntity> files = fileRepository.findByProductIdAndStatus(product.getId(), FileStatus.ACTIVE);
        assertThat(files).hasSize(2);
        assertThat(files).extracting(FileEntity::getFileType).containsExactlyInAnyOrder("PREVIEW", "SOURCE");
    }

    @Test
    void findByUuidAndStatus_Found() {
        Optional<FileEntity> found = fileRepository.findByUuidAndStatus(filePreview.getUuid(), FileStatus.ACTIVE);
        assertThat(found).isPresent();
        assertThat(found.get().getUuid()).isEqualTo(filePreview.getUuid());
    }

    @Test
    void findByUuidAndStatus_NotFound_WrongStatus() {
        // Change filePreview status to DELETED
        filePreview.setStatus(FileStatus.DELETED);
        entityManager.merge(filePreview);
        entityManager.flush();

        Optional<FileEntity> found = fileRepository.findByUuidAndStatus(filePreview.getUuid(), FileStatus.ACTIVE);
        assertThat(found).isEmpty();
    }

    @Test
    void findByProductIdAndFileTypeAndSecurityStatusAndStatus() {
        List<FileEntity> files = fileRepository.findByProductIdAndFileTypeAndSecurityStatusAndStatus(
                product.getId(), "PREVIEW", FileSecurityStatus.CLEAN.name(), FileStatus.ACTIVE);
        assertThat(files).hasSize(1);
        assertThat(files.get(0).getUuid()).isEqualTo(filePreview.getUuid());
    }

    @Test
    void findByProductIdAndFileTypeAndStatus() {
        List<FileEntity> files = fileRepository.findByProductIdAndFileTypeAndStatus(
                product.getId(), "SOURCE", FileStatus.ACTIVE);
        assertThat(files).hasSize(1);
        assertThat(files.get(0).getUuid()).isEqualTo(fileSource.getUuid());
    }
}