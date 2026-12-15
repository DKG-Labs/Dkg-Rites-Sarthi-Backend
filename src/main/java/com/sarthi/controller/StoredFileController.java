package com.sarthi.controller;

import com.sarthi.service.AzureBlobStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Streams a stored file (IC, annexure, TC, image …) by its saved Azure blob URL, read with the server's Azure key.
 * Needed because public (anonymous) access on the storage account is off, so browsers cannot open blob URLs.
 * Logged-in users only (default security rule); only URLs on this server's own storage accounts are accepted.
 */
@Slf4j
@RestController
@RequestMapping("/api/stored-file")
@RequiredArgsConstructor
public class StoredFileController {

    private final AzureBlobStorageService azureBlobStorageService;

    @GetMapping
    public ResponseEntity<byte[]> file(@RequestParam String url) {
        if (!azureBlobStorageService.isOwnStorageUrl(url)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        try {
            byte[] bytes = azureBlobStorageService.downloadFileByPath(url.trim());
            if (bytes == null || bytes.length == 0) return ResponseEntity.notFound().build();
            String path = url.contains("?") ? url.substring(0, url.indexOf('?')) : url;
            String name = java.net.URLDecoder.decode(path.substring(path.lastIndexOf('/') + 1), java.nio.charset.StandardCharsets.UTF_8);
            name = name.contains("/") ? name.substring(name.lastIndexOf('/') + 1) : name;
            return ResponseEntity.ok()
                    .contentType(mediaType(name))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name.replaceAll("[^a-zA-Z0-9._-]", "_") + "\"")
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=600")
                    .body(bytes);
        } catch (Exception e) {
            log.warn("Stored file not readable: {} ({})", url, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    private static MediaType mediaType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (n.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (n.endsWith(".zip")) return MediaType.parseMediaType("application/zip");
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
