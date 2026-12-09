package com.healthrecords.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService service;

    @BeforeEach
    void setUp() {
        service = new FileStorageService();
        ReflectionTestUtils.setField(service, "uploadDir", tempDir.toString());
    }

    @Test
    void storesAndRetrievesAValidPdfInsideUploadDirectory() throws Exception {
        byte[] pdf = "%PDF-1.7\nDemo file".getBytes();
        MockMultipartFile upload = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", pdf);

        String storedPath = service.storeFile(upload);
        Path path = Path.of(storedPath);

        assertTrue(path.startsWith(tempDir));
        assertArrayEquals(pdf, service.getFile(storedPath));

        service.deleteFile(storedPath);
        assertFalse(Files.exists(path));
    }

    @Test
    void rejectsAnExtensionAndContentTypeMismatch() {
        MockMultipartFile upload = new MockMultipartFile(
                "file", "report.pdf", "image/png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});

        assertThrows(IllegalArgumentException.class, () -> service.storeFile(upload));
    }

    @Test
    void rejectsPathsOutsideTheUploadDirectory() {
        Path outside = tempDir.getParent().resolve("not-an-upload.pdf");
        assertThrows(IllegalArgumentException.class, () -> service.getFile(outside.toString()));
    }
}
