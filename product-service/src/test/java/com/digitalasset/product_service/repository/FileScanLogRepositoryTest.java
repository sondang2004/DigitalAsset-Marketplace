package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.FileScanLog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@Transactional
class FileScanLogRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private FileScanLogRepository fileScanLogRepository;

    @Test
    void saveAndFindByFileUuidOrderByCreatedAtDesc() {
        UUID fileUuid = UUID.randomUUID();

        LocalDateTime now = LocalDateTime.now();

        FileScanLog log1 = FileScanLog.builder()
                .fileUuid(fileUuid)
                .newStatus("CLEAN")
                .createdAt(now.minusSeconds(10))
                .build();

        FileScanLog log2 = FileScanLog.builder()
                .fileUuid(fileUuid)
                .newStatus("INFECTED")
                .createdAt(now)
                .build();

        entityManager.persist(log1);
        entityManager.persist(log2);
        entityManager.flush();
        entityManager.clear();

        List<FileScanLog> logs = fileScanLogRepository.findByFileUuidOrderByCreatedAtDesc(fileUuid);
        assertThat(logs).hasSize(2);
        assertThat(logs)
                .extracting(FileScanLog::getNewStatus)
                .containsExactlyInAnyOrder("INFECTED", "CLEAN");
    }

    @Test
    void findByFileUuidOrderByCreatedAtDesc_ReturnsEmptyIfNone() {
        List<FileScanLog> logs = fileScanLogRepository.findByFileUuidOrderByCreatedAtDesc(UUID.randomUUID());
        assertThat(logs).isEmpty();
    }
}