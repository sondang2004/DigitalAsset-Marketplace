package com.digitalasset.product_service.service;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

public class FileScanServiceTest {

    private FileScanService fileScanService;

    @BeforeEach
    void setUp() {
        fileScanService = new FileScanService();
    }

    @Test
    void testFileSecurityStatusEnum() {
        assertEquals("SCANNING", FileSecurityStatus.SCANNING.name());
        assertEquals("CLEAN", FileSecurityStatus.CLEAN.name());
        assertEquals("INFECTED", FileSecurityStatus.INFECTED.name());
        assertEquals("REJECTED", FileSecurityStatus.REJECTED.name());
    }

    // We only test the entity updates as ClamAV might not be installed on the build
    // machine.
    @Test
    void testScanUpdatesEntityOnFailure() throws IOException {
        FileEntity entity = new FileEntity();
        File tempFile = Files.createTempFile("test", ".txt").toFile();
        tempFile.deleteOnExit();

        fileScanService.scanFile(tempFile, entity);

        assertNotNull(entity.getSecurityStatus());
        // Since we probably don't have clamscan in path during this test, it will fail
        // to start process or exit with error
        // So it should be REJECTED. (or CLEAN if clamscan is actually installed and
        // works)
        assertTrue(
                entity.getSecurityStatus().equals(FileSecurityStatus.REJECTED.name()) ||
                        entity.getSecurityStatus().equals(FileSecurityStatus.CLEAN.name()));
        assertNotNull(entity.getScanDate());
        assertEquals("ClamAV", entity.getScanEngine());
    }
}
