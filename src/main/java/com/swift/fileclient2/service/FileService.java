package com.swift.fileclient2.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@Slf4j
public class FileService {

    private final RestTemplate restTemplate;
    private static final String[] ALLOWED_EXTENSIONS = {".zip", ".yml", ".yaml", ".json"};
    private static final String SERVER_URL = "http://localhost:8080/api/files/upload";

    public FileService() {
        this.restTemplate = new RestTemplate();
    }

    public ResponseEntity<String> uploadFile(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String fileExtension = getFileExtension(originalFilename).toLowerCase();

        // Check if file needs to be zipped
        if (!isAllowedExtension(fileExtension)) {
            log.info("File {} needs to be zipped", originalFilename);
            File zipFile = createZipFile(file);
            return uploadZipFile(zipFile, originalFilename);
        } else {
            log.info("Uploading allowed file: {}", originalFilename);
            return uploadToServer(file);
        }
    }

    private boolean isAllowedExtension(String extension) {
        for (String allowed : ALLOWED_EXTENSIONS) {
            if (allowed.equalsIgnoreCase(extension)) {
                return true;
            }
        }
        return false;
    }

    private File createZipFile(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String zipFileName = originalFilename.substring(0, originalFilename.lastIndexOf('.')) + ".zip";

        Path tempZipFile = Files.createTempFile("upload_", ".zip");

        try (ZipOutputStream zipOut = new ZipOutputStream(new FileOutputStream(tempZipFile.toFile()));
             InputStream fileIn = file.getInputStream()) {

            ZipEntry zipEntry = new ZipEntry(originalFilename);
            zipOut.putNextEntry(zipEntry);

            byte[] buffer = new byte[8192];
            int len;
            while ((len = fileIn.read(buffer)) > 0) {
                zipOut.write(buffer, 0, len);
            }

            zipOut.closeEntry();
        }

        log.info("Created zip file: {} for original file: {}", zipFileName, originalFilename);
        return tempZipFile.toFile();
    }

    private ResponseEntity<String> uploadZipFile(File zipFile, String originalFilename) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new FileSystemResource(zipFile));

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            log.info("Uploading zipped file: {} (Original: {})", zipFile.getName(), originalFilename);
            ResponseEntity<String> response = restTemplate.postForEntity(SERVER_URL, requestEntity, String.class);

            // Clean up temporary zip file
            Files.deleteIfExists(zipFile.toPath());

            return response;
        } catch (Exception e) {
            log.error("Failed to upload zip file", e);
            throw new RuntimeException("Failed to upload file", e);
        }
    }

    private ResponseEntity<String> uploadToServer(MultipartFile file) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new MultipartInputStreamFileResource(file.getInputStream(), file.getOriginalFilename()));

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(body, headers);

            return restTemplate.postForEntity(SERVER_URL, requestEntity, String.class);
        } catch (Exception e) {
            log.error("Failed to upload file", e);
            throw new RuntimeException("Failed to upload file", e);
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf(".") == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf("."));
    }

    // Helper class to convert MultipartFile to FileSystemResource
    private static class MultipartInputStreamFileResource extends org.springframework.core.io.InputStreamResource {
        private final String filename;

        public MultipartInputStreamFileResource(InputStream inputStream, String filename) {
            super(inputStream);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return this.filename;
        }

        @Override
        public long contentLength() {
            return -1; // unknown
        }
    }
}
