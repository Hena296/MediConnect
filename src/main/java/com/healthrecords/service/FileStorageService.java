package com.healthrecords.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${file.upload-dir}")
    private String uploadDir;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final List<String> ALLOWED_FILE_TYPES = Arrays.asList(
            "application/pdf", "image/jpeg", "image/png"
    );

    public void validateFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size exceeds the 10MB limit");
        }

        String contentType = file.getContentType();
        String originalFilename = file.getOriginalFilename();
        String extension = getSafeExtension(originalFilename);
        if (contentType == null || !ALLOWED_FILE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Only PDF, JPEG, and PNG files are supported");
        }

        boolean extensionMatches =
                ("pdf".equals(extension) && "application/pdf".equals(contentType))
                || (("jpg".equals(extension) || "jpeg".equals(extension)) && "image/jpeg".equals(contentType))
                || ("png".equals(extension) && "image/png".equals(contentType));
        if (!extensionMatches) {
            throw new IllegalArgumentException("File extension does not match its content type");
        }

        byte[] signature;
        try (InputStream input = file.getInputStream()) {
            signature = input.readNBytes(8);
        }
        if (!hasExpectedSignature(extension, signature)) {
            throw new IllegalArgumentException("The uploaded file content does not match the supported file type");
        }
    }

    public String storeFile(MultipartFile file) throws IOException {
        validateFile(file);

        Path uploadRoot = getUploadRoot();
        Files.createDirectories(uploadRoot);

        String extension = getSafeExtension(file.getOriginalFilename());
        String filename = UUID.randomUUID() + "." + extension;
        Path filePath = uploadRoot.resolve(filename).normalize();
        if (!filePath.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("Invalid upload path");
        }

        try (InputStream input = file.getInputStream()) {
            Files.copy(input, filePath);
        }
        return filePath.toString();
    }

    public byte[] getFile(String filePath) throws IOException {
        Path path = resolveStoredPath(filePath);
        return Files.readAllBytes(path);
    }

    public ResponseEntity<byte[]> createFileResponse(String filePath, String fileName, String contentType) throws IOException {
        if (contentType == null || !ALLOWED_FILE_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Unsupported stored file type");
        }

        byte[] fileContent = getFile(filePath);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(contentType));
        String safeFileName = fileName == null ? "download" :
                fileName.replace("\r", "").replace("\n", "")
                        .replace("\\", "_").replace("/", "_");
        headers.setContentDispositionFormData("attachment", safeFileName);
        headers.setContentLength(fileContent.length);
        return ResponseEntity.ok().headers(headers).body(fileContent);
    }

    public void deleteFile(String filePath) throws IOException {
        if (filePath != null && !filePath.isBlank()) {
            Files.deleteIfExists(resolveStoredPath(filePath));
        }
    }

    private Path getUploadRoot() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    private Path resolveStoredPath(String filePath) {
        Path root = getUploadRoot();
        Path candidate = Paths.get(filePath).toAbsolutePath().normalize();
        if (!candidate.startsWith(root) || candidate.equals(root)) {
            throw new IllegalArgumentException("Invalid stored file path");
        }
        return candidate;
    }

    private String getSafeExtension(String originalFilename) {
        if (originalFilename == null) {
            throw new IllegalArgumentException("A filename is required");
        }
        String name = Paths.get(originalFilename).getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            throw new IllegalArgumentException("File must have a supported extension");
        }
        String extension = name.substring(dot + 1);
        if (!List.of("pdf", "jpg", "jpeg", "png").contains(extension)) {
            throw new IllegalArgumentException("Only PDF, JPEG, and PNG files are supported");
        }
        return extension;
    }

    private boolean hasExpectedSignature(String extension, byte[] bytes) {
        if ("pdf".equals(extension)) {
            return bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                    && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
        }
        if ("jpg".equals(extension) || "jpeg".equals(extension)) {
            return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
        }
        if ("png".equals(extension)) {
            byte[] signature = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
            return Arrays.equals(signature, bytes);
        }
        return false;
    }
}
