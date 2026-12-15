package com.sarthi.service;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.sarthi.entity.certificate.CertificateStorage;
import com.sarthi.repository.certificate.CertificateStorageRepository;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Optional;
import java.awt.image.BufferedImage;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.ImageOutputStream;


@Service
@Slf4j
public class AzureBlobStorageService {

    @Value("${azure.storage.connection-string}")
    private String connectionString;

    @Value("${azure.storage.uat-connection-string:}")
    private String uatConnectionString;

    @Value("${azure.storage.prod-connection-string:}")
    private String prodConnectionString;

    @Value("${azure.storage.container-name}")
    private String containerName;

    private BlobContainerClient containerClient;

    @Autowired
    private CertificateStorageRepository certificateStorageRepository;

    private BlobContainerClient getContainerClient() {
        if (containerClient == null) {
            BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                    .connectionString(connectionString)
                    .buildClient();
            containerClient = blobServiceClient.createBlobContainerIfNotExists(containerName);
        }
        return containerClient;
    }

    private BlobContainerClient getContainerClient(String targetContainerName) {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        return blobServiceClient.createBlobContainerIfNotExists(targetContainerName);
    }

    /**
     * Uploads a base64 encoded PDF to Azure Blob Storage
     * 
     * @param base64Data The base64 encoded PDF content
     * @param fileName   The name of the file to store
     * @return The URL of the uploaded blob
     */
    public String uploadBase64File(String base64Data, String fileName) {
        return uploadBase64File(base64Data, fileName, this.containerName);
    }

    public String uploadBase64File(String base64Data, String fileName, String targetContainerName, int targetKB) {
        // Temporarily redirect to the main upload with a custom target size by wrapping
        // We do this without duplicating logic: swap compression target via a thread-local approach
        // is complex; instead we inline a targeted variant here.
        try {
            if (base64Data.contains(",")) {
                base64Data = base64Data.split(",")[1];
            }

            boolean isImage = fileName.toLowerCase().endsWith(".jpg")
                    || fileName.toLowerCase().endsWith(".jpeg")
                    || fileName.toLowerCase().endsWith(".png");

            byte[] decodedBytes = decodeBase64(base64Data);

            if (isImage) {
                decodedBytes = compressToTargetSize(decodedBytes, targetKB);
            }

            if (isLocalOrInvalidAzure()) {
                return saveToLocalUploads(fileName, decodedBytes);
            }

            try {
                ByteArrayInputStream inputStream = new ByteArrayInputStream(decodedBytes);
                BlobClient blobClient = getContainerClient(targetContainerName).getBlobClient(fileName);
                blobClient.upload(inputStream, decodedBytes.length, true);
                return blobClient.getBlobUrl();
            } catch (Exception azureEx) {
                log.warn("Azure upload failed ({}), saving locally: {}", azureEx.getMessage(), fileName);
                return saveToLocalUploads(fileName, decodedBytes);
            }

        } catch (Exception e) {
            log.error("Error uploading file: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to upload file to storage", e);
        }
    }



    public byte[] decodeBase64(String base64) {

        if(base64.contains(",")){
            base64 = base64.split(",")[1];
        }

        return java.util.Base64.getDecoder().decode(base64);

    }

    private BufferedImage resizeImage(BufferedImage image)
            throws IOException {

        if(image.getWidth() <= 1024){
            return image;
        }

        double ratio =
                (double) image.getHeight() / image.getWidth();

        int newHeight =
                (int)(1024 * ratio);

        ByteArrayOutputStream bos =
                new ByteArrayOutputStream();

        Thumbnails.of(image)
                .size(1024,newHeight)
                .outputFormat("jpg")
                .toOutputStream(bos);

        return ImageIO.read(
                new ByteArrayInputStream(
                        bos.toByteArray()));
    }
    private boolean isLocalOrInvalidAzure() {
        if (connectionString == null || connectionString.trim().isEmpty()) return true;
        String trimmed = connectionString.trim().replace("\"", "").replace("'", "");
        return trimmed.equals("sdfghjk") || trimmed.length() < 25 || !trimmed.contains("DefaultEndpointsProtocol=");
    }

    private String saveToLocalUploads(String fileName, byte[] data) {
        try {
            java.io.File dir = new java.io.File("uploads/inspection_images");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            java.io.File file = new java.io.File(dir, fileName);
            java.nio.file.Files.write(file.toPath(), data);
            log.info("Saved inspection image to local storage: {}", file.getAbsolutePath());
            return "/api/images/" + fileName;
        } catch (Exception e) {
            log.error("Failed to save local file {}: {}", fileName, e.getMessage(), e);
            return "/api/images/" + fileName;
        }
    }

    public String uploadBase64File(String base64Data, String fileName, String targetContainerName) {
        try {
            log.info("Uploading file to storage container '{}': {}", targetContainerName, fileName);
            
            // Remove header if present (e.g., data:image/png;base64,)
            if (base64Data.contains(",")) {
                base64Data = base64Data.split(",")[1];
            }
            
            boolean isImage = fileName.toLowerCase().endsWith(".jpg") || 
                              fileName.toLowerCase().endsWith(".jpeg") || 
                              fileName.toLowerCase().endsWith(".png");

            byte[] decodedBytes = decodeBase64(base64Data);

            if (isImage) {
                decodedBytes = compressToTargetSize(decodedBytes, 100); // target 100 KB
            } else if (fileName.toLowerCase().endsWith(".pdf")) {
                decodedBytes = compressPdfBytes(decodedBytes);
            }
            
            // If connection string is invalid or placeholder, save locally as fallback
            if (isLocalOrInvalidAzure()) {
                log.info("Azure connection string is not set or placeholder ('{}'), saving locally to uploads/inspection_images", connectionString);
                return saveToLocalUploads(fileName, decodedBytes);
            }

            try {
                ByteArrayInputStream inputStream = new ByteArrayInputStream(decodedBytes);
                BlobClient blobClient = getContainerClient(targetContainerName).getBlobClient(fileName);
                blobClient.upload(inputStream, decodedBytes.length, true);
                
                String blobUrl = blobClient.getBlobUrl();
                log.info("File uploaded successfully to Azure. URL: {}", blobUrl);
                return blobUrl;
            } catch (Exception azureEx) {
                log.warn("Azure upload failed ({}), falling back to local file storage for: {}", azureEx.getMessage(), fileName);
                return saveToLocalUploads(fileName, decodedBytes);
            }
            
        } catch (Exception e) {
            log.error("Error uploading file: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to upload file to storage", e);
        }
    }

    /**
     * Checks if a PDF is digitally signed (eSign / DSC / PKCS#7 / PAdES).
     * Modifying a digitally signed PDF invalidates its cryptographic signature.
     */
    public boolean isPdfDigitallySigned(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) return false;
        try {
            com.lowagie.text.pdf.PdfReader reader = new com.lowagie.text.pdf.PdfReader(pdfBytes);
            com.lowagie.text.pdf.AcroFields fields = reader.getAcroFields();
            if (fields != null && fields.getSignatureNames() != null && !fields.getSignatureNames().isEmpty()) {
                reader.close();
                return true;
            }
            reader.close();
        } catch (Exception ignored) {}

        try {
            String pdfHeaderSample = new String(pdfBytes, 0, Math.min(pdfBytes.length, 32768), java.nio.charset.StandardCharsets.ISO_8859_1);
            String pdfTrailerSample = new String(pdfBytes, Math.max(0, pdfBytes.length - 32768), Math.min(pdfBytes.length, 32768), java.nio.charset.StandardCharsets.ISO_8859_1);
            if (pdfHeaderSample.contains("/ByteRange") || pdfTrailerSample.contains("/ByteRange") ||
                pdfHeaderSample.contains("/adbe.pkcs7") || pdfTrailerSample.contains("/adbe.pkcs7") ||
                pdfHeaderSample.contains("/ETSI.CAdES") || pdfTrailerSample.contains("/ETSI.CAdES")) {
                return true;
            }
        } catch (Exception ignored) {}

        return false;
    }

    /**
     * Compresses PDF bytes using OpenPDF FullCompression and maximum deflate level (9).
     * Preserves digitally signed / e-signed PDFs as modifying them invalidates cryptographic signatures.
     */
    public byte[] compressPdfBytes(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) return pdfBytes;

        // Never compress/modify digitally signed PDFs post-signing
        if (isPdfDigitallySigned(pdfBytes)) {
            log.info("PDF is digitally signed. Preserving exact signed bytes to keep signature valid.");
            return pdfBytes;
        }

        try {
            com.lowagie.text.pdf.PdfReader reader = new com.lowagie.text.pdf.PdfReader(pdfBytes);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            com.lowagie.text.pdf.PdfStamper stamper = new com.lowagie.text.pdf.PdfStamper(reader, baos, com.lowagie.text.pdf.PdfWriter.VERSION_1_5);
            stamper.setFullCompression();
            stamper.getWriter().setCompressionLevel(9);
            stamper.close();
            reader.close();
            byte[] compressed = baos.toByteArray();
            log.info("PDF compressed from {} bytes to {} bytes ({:.2f}% size)", 
                     pdfBytes.length, compressed.length, 
                     (compressed.length * 100.0 / pdfBytes.length));
            return (compressed.length < pdfBytes.length) ? compressed : pdfBytes;
        } catch (Exception e) {
            log.warn("PDF compression skipped or failed, using original bytes: {}", e.getMessage());
            return pdfBytes;
        }
    }

    /**
     * Uploads raw bytes to Azure Blob Storage
     *
     * @param fileBytes The byte array to upload
     * @param fileName The name of the file to store
     * @param targetContainerName The container name
     * @return The URL of the uploaded blob
     */
    public String uploadFileBytes(byte[] fileBytes, String fileName, String targetContainerName) {
        try {
            log.info("Uploading file bytes to Azure Blob Storage container '{}': {}", targetContainerName, fileName);
            if (fileName.toLowerCase().endsWith(".pdf")) {
                fileBytes = compressPdfBytes(fileBytes);
            }
            ByteArrayInputStream inputStream = new ByteArrayInputStream(fileBytes);
            BlobClient blobClient = getContainerClient(targetContainerName).getBlobClient(fileName);
            blobClient.upload(inputStream, fileBytes.length, true);
            String blobUrl = blobClient.getBlobUrl();
            log.info("File uploaded successfully. URL: {}", blobUrl);
            return blobUrl;
        } catch (Exception e) {
            log.error("Error uploading file bytes to Azure: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to upload file bytes to Azure storage", e);
        }
    }
    
    public String uploadFileBytes(byte[] fileBytes, String fileName) {
        return uploadFileBytes(fileBytes, fileName, this.containerName);
    }

    /** Uploads bytes exactly as given (no PDF compression) with the given content type; returns the blob URL. */
    public String uploadRawBytes(byte[] fileBytes, String blobName, String targetContainerName, String contentType) {
        BlobClient blobClient = getContainerClient(targetContainerName).getBlobClient(blobName);
        blobClient.upload(new ByteArrayInputStream(fileBytes), fileBytes.length, true);
        blobClient.setHttpHeaders(new com.azure.storage.blob.models.BlobHttpHeaders().setContentType(contentType));
        log.info("Uploaded '{}' ({} bytes) to container '{}'", blobName, fileBytes.length, targetContainerName);
        return blobClient.getBlobUrl();
    }

    /**
     * Deletes a file from Azure Blob Storage using the default container
     *
     * @param fileName The name of the file to delete
     * @return true if the blob existed and was deleted, false otherwise
     */
    public boolean deleteFile(String fileName) {
        return deleteFile(fileName, this.containerName);
    }

    /**
     * Deletes a file from a specific Azure Blob Storage container
     *
     * @param fileName The name of the file to delete
     * @param targetContainerName The container name
     * @return true if the blob existed and was deleted, false otherwise
     */
    public boolean deleteFile(String fileName, String targetContainerName) {
        try {
            log.info("Deleting file from Azure Blob Storage container '{}': {}", targetContainerName, fileName);
            BlobContainerClient targetContainer = getContainerClient(targetContainerName);
            BlobClient blobClient = targetContainer.getBlobClient(fileName);
            boolean deleted = blobClient.deleteIfExists();
            log.info("File '{}' deletion status in container '{}': {}", fileName, targetContainerName, deleted);
            return deleted;
        } catch (Exception e) {
            log.error("Error deleting file '{}' from Azure container '{}': {}", fileName, targetContainerName, e.getMessage(), e);
            throw new RuntimeException("Failed to delete file from Azure storage", e);
        }
    }

    private byte[] compressToTargetSize(byte[] imageBytes, int targetKB) {

        try {

            int targetBytes = targetKB * 1024;

            BufferedImage image =
                    ImageIO.read(new ByteArrayInputStream(imageBytes));

            if (image == null) {
                return imageBytes;
            }

            // Convert PNG with transparency to RGB
            if (image.getColorModel().hasAlpha()) {

                BufferedImage rgb =
                        new BufferedImage(
                                image.getWidth(),
                                image.getHeight(),
                                BufferedImage.TYPE_INT_RGB);

                Graphics2D g = rgb.createGraphics();
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g.drawImage(image, 0, 0, null);
                g.dispose();

                image = rgb;
            }

            // Resize to max width 1024
            image = resizeImage(image);

            byte[] bestImage = imageBytes;

            while (true) {

                float low = 0.10f;
                float high = 1.00f;

                byte[] candidate = null;

                // Binary Search
                while (high - low > 0.02f) {

                    float quality = (low + high) / 2;

                    byte[] compressed =
                            compressWithQuality(image, quality);

                    if (compressed.length > targetBytes) {

                        high = quality;

                    } else {

                        candidate = compressed;
                        low = quality;
                    }

                }

                if (candidate != null) {

                    bestImage = candidate;

                    if (candidate.length <= targetBytes) {
                        break;
                    }
                }

                // Still larger than target?
                // Reduce image dimensions by 10%

                int newWidth =
                        (int) (image.getWidth() * 0.9);

                int newHeight =
                        (int) (image.getHeight() * 0.9);

                if (newWidth < 300 || newHeight < 300) {
                    break;
                }

                ByteArrayOutputStream bos =
                        new ByteArrayOutputStream();

                Thumbnails.of(image)
                        .size(newWidth, newHeight)
                        .outputFormat("jpg")
                        .toOutputStream(bos);

                image = ImageIO.read(
                        new ByteArrayInputStream(
                                bos.toByteArray()));

            }

            return bestImage;

        } catch (Exception e) {

            log.error("Compression Failed", e);

            return imageBytes;

        }

    }

    private byte[] compressWithQuality(
            BufferedImage image,
            float quality) throws Exception {

        ByteArrayOutputStream bos =
                new ByteArrayOutputStream();

        ImageWriter writer =
                ImageIO.getImageWritersByFormatName("jpg").next();

        ImageWriteParam param =
                writer.getDefaultWriteParam();

        param.setCompressionMode(
                ImageWriteParam.MODE_EXPLICIT);

        param.setCompressionQuality(quality);

        ImageOutputStream ios =
                ImageIO.createImageOutputStream(bos);

        writer.setOutput(ios);

        writer.write(
                null,
                new IIOImage(image, null, null),
                param);

        ios.close();

        writer.dispose();

        return bos.toByteArray();

    }


/*
    private byte[] compressImage(byte[] imageBytes) {
        try {
            // Read image from byte array
            ByteArrayInputStream bis = new ByteArrayInputStream(imageBytes);
            BufferedImage image = ImageIO.read(bis);
            if (image == null) {
                log.warn("Could not read image for compression. Uploading raw bytes.");
                return imageBytes;
            }

            // Paint transparent background to white if image has transparency channel (for JPEG compatibility)
            if (image.getType() == BufferedImage.TYPE_INT_ARGB || image.getColorModel().hasAlpha()) {
                BufferedImage rgbImage = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D g2d = rgbImage.createGraphics();
                g2d.setColor(java.awt.Color.WHITE);
                g2d.fillRect(0, 0, image.getWidth(), image.getHeight());
                g2d.drawImage(image, 0, 0, null);
                g2d.dispose();
                image = rgbImage;
            }

            // Target size in bytes: 50 KB
            int targetSize = 50 * 1024;
            
            // If the original image is already smaller than target, return as-is
            if (imageBytes.length <= targetSize) {
                log.info("Image size ({} KB) is below target. Skipping compression.", imageBytes.length / 1024);
                return imageBytes;
            }

            byte[] compressedBytes = imageBytes;
            float quality = 0.8f;
            
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
            if (!writers.hasNext()) {
                log.warn("No JPEG writer found. Uploading raw bytes.");
                return imageBytes;
            }
            ImageWriter writer = writers.next();

            while (quality >= 0.1f) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                ImageOutputStream ios = ImageIO.createImageOutputStream(bos);
                writer.setOutput(ios);

                ImageWriteParam param = writer.getDefaultWriteParam();
                if (param.canWriteCompressed()) {
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionType(param.getCompressionTypes()[0]);
                    param.setCompressionQuality(quality);
                }

                writer.write(null, new javax.imageio.IIOImage(image, null, null), param);
                ios.flush();
                ios.close();
                
                byte[] tempBytes = bos.toByteArray();
                
                // If it meets the target size, or we are at minimum quality, we use it
                if (tempBytes.length <= targetSize || quality <= 0.15f) {
                    compressedBytes = tempBytes;
                    break;
                }
                
                // Otherwise reduce quality
                quality -= 0.15f;
            }
            
            writer.dispose();
            log.info("Compressed image from {} KB to {} KB", imageBytes.length / 1024, compressedBytes.length / 1024);
            return compressedBytes;

        } catch (Exception e) {
            log.error("Failed to compress image: {}", e.getMessage(), e);
            return imageBytes;
        }
    }*/

    /**
     * Downloads a file from Azure Blob Storage as base64
     */
    public String downloadAsBase64(String fileName) {
        byte[] content = downloadFile(fileName);
        return Base64.getEncoder().encodeToString(content);
    }

    /**
     * Downloads a file from Azure Blob Storage (or local fallback) by blob name, relative path, or full Azure URL.
     */
    public byte[] downloadFile(String fileName) {
        return downloadFileByPath(fileName);
    }

    /**
     * Resolves and downloads a file from configured Azure storage accounts/containers or local disk.
     * Supports plain blob names, relative paths (e.g. /api/images/...), and full Azure Blob URLs.
     */
    public byte[] downloadFileByPath(String pathOrFileName) {
        if (pathOrFileName == null || pathOrFileName.trim().isEmpty()) {
            throw new IllegalArgumentException("File name cannot be empty");
        }

        String trimmed = pathOrFileName.trim();
        String urlAccount = null;
        String urlContainer = null;
        String urlBlobPath = null;
        String rawName = trimmed;

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            try {
                java.net.URI uri = new java.net.URI(trimmed);
                String host = uri.getHost();
                if (host != null && host.contains(".blob.core.windows.net")) {
                    urlAccount = host.substring(0, host.indexOf(".blob.core.windows.net"));
                }
                String path = uri.getRawPath();
                if (path != null) {
                    if (path.startsWith("/")) path = path.substring(1);
                    int firstSlash = path.indexOf('/');
                    if (firstSlash > 0) {
                        urlContainer = path.substring(0, firstSlash);
                        urlBlobPath = path.substring(firstSlash + 1);
                        rawName = urlBlobPath.contains("/")
                                ? urlBlobPath.substring(urlBlobPath.lastIndexOf('/') + 1)
                                : urlBlobPath;
                    }
                }
            } catch (Exception e) {
                log.debug("Could not parse storage URL '{}': {}", trimmed, e.getMessage());
            }
        } else {
            String withoutQuery = trimmed.contains("?") ? trimmed.substring(0, trimmed.indexOf('?')) : trimmed;
            rawName = withoutQuery.contains("/")
                    ? withoutQuery.substring(withoutQuery.lastIndexOf('/') + 1)
                    : withoutQuery;
        }

        String decodedName = decodeBlobSegment(rawName);
        String decodedBlobPath = urlBlobPath != null ? decodeBlobSegment(urlBlobPath) : null;

        java.util.Set<String> candidates = buildCandidateBlobNames(rawName, decodedName, urlBlobPath, decodedBlobPath);
        boolean allowTokenFuzzySearch = !decodedName.toLowerCase().startsWith("tc_");

        java.util.List<String> connStrings = resolveOrderedConnectionStrings(urlAccount);
        java.util.List<String> primaryContainers = new java.util.ArrayList<>();
        if (urlContainer != null && !urlContainer.isBlank()) {
            primaryContainers.add(urlContainer.trim());
        }
        if (containerName != null && !containerName.isBlank() && !primaryContainers.contains(containerName.trim())) {
            primaryContainers.add(containerName.trim());
        }

        java.util.List<String> secondaryContainers = new java.util.ArrayList<>();
        for (String extra : java.util.List.of("certificates", "sarthi-uploads", "ercinspectionimages-uat")) {
            if (!primaryContainers.contains(extra)) {
                secondaryContainers.add(extra);
            }
        }

        try {
            log.debug("Resolving file '{}' (urlAccount={}, urlContainer={}, accounts={}, primaryContainers={})",
                    decodedName, urlAccount, urlContainer, connStrings.size(), primaryContainers);

            // 1. Try primary containers (URL container + configured default container) across all storage accounts
            byte[] found = downloadFromAccountsAndContainers(
                    connStrings, primaryContainers, candidates, allowTokenFuzzySearch, decodedName);
            if (found != null) {
                return found;
            }

            // 2. Try secondary containers across all storage accounts
            found = downloadFromAccountsAndContainers(
                    connStrings, secondaryContainers, candidates, false, decodedName);
            if (found != null) {
                return found;
            }

            // 3. For tc_<vendor>_<tc>_<ts>.pdf, check exact tc prefix across accounts/primary containers
            if (decodedName.toLowerCase().startsWith("tc_")) {
                found = tryTcPrefixLookup(connStrings, primaryContainers, decodedName);
                if (found != null) {
                    return found;
                }
            }

            // 4. Check local disk fallback
            found = tryReadFromLocalStorage(candidates);
            if (found != null) {
                return found;
            }

            // 5. Direct HTTP stream fallback (covers public/SAS URLs or external storage endpoints)
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                found = tryDirectHttpDownload(trimmed);
                if (found != null) {
                    return found;
                }
            }

            log.warn("File not found in storage: '{}' (urlAccount={}, urlContainer={}, checkedAccounts={}, primaryContainers={})",
                    decodedName, urlAccount, urlContainer, connStrings.size(), primaryContainers);
            throw new RuntimeException("File not found in storage: " + decodedName);
        } catch (Exception e) {
            log.error("Error downloading file from Azure: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to download file from Azure: " + e.getMessage(), e);
        }
    }

    private String decodeBlobSegment(String value) {
        if (value == null) return "";
        try {
            return java.net.URLDecoder.decode(value.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return value;
        }
    }

    private boolean isValidAzureConnectionString(String conn) {
        if (conn == null || conn.trim().isEmpty()) return false;
        String trimmed = conn.trim().replace("\"", "").replace("'", "");
        return !trimmed.equals("sdfghjk") && trimmed.length() >= 25 && trimmed.contains("DefaultEndpointsProtocol=");
    }

    /** True when the URL is https on one of the storage accounts configured for this server (local / UAT / prod). */
    public boolean isOwnStorageUrl(String url) {
        if (url == null || url.isBlank()) return false;
        try {
            java.net.URI uri = new java.net.URI(url.trim());
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null
                    || !host.toLowerCase().endsWith(".blob.core.windows.net")) {
                return false;
            }
            String token = "accountname=" + host.substring(0, host.toLowerCase().indexOf(".blob.core.windows.net")).toLowerCase();
            return resolveOrderedConnectionStrings(null).stream().anyMatch(c -> c.toLowerCase().contains(token));
        } catch (Exception e) {
            return false;
        }
    }

    private java.util.List<String> resolveOrderedConnectionStrings(String preferredAccount) {
        java.util.List<String> available = new java.util.ArrayList<>();
        for (String candidate : java.util.List.of(
                connectionString != null ? connectionString : "",
                uatConnectionString != null ? uatConnectionString : "",
                prodConnectionString != null ? prodConnectionString : "")) {
            String trimmed = candidate.trim();
            if (isValidAzureConnectionString(trimmed) && !available.contains(trimmed)) {
                available.add(trimmed);
            }
        }

        if (preferredAccount == null || preferredAccount.isBlank()) {
            return available;
        }

        String accountToken = "accountname=" + preferredAccount.trim().toLowerCase();
        java.util.List<String> ordered = new java.util.ArrayList<>();
        for (String conn : available) {
            if (conn.toLowerCase().contains(accountToken)) {
                ordered.add(conn);
            }
        }
        for (String conn : available) {
            if (!ordered.contains(conn)) {
                ordered.add(conn);
            }
        }
        return ordered;
    }

    private java.util.Set<String> buildCandidateBlobNames(
            String rawName, String decodedName, String urlBlobPath, String decodedBlobPath) {
        java.util.Set<String> candidates = new java.util.LinkedHashSet<>();
        if (decodedBlobPath != null && !decodedBlobPath.isBlank()) candidates.add(decodedBlobPath.trim());
        if (urlBlobPath != null && !urlBlobPath.isBlank()) candidates.add(urlBlobPath.trim());
        if (decodedName != null && !decodedName.isBlank()) candidates.add(decodedName.trim());
        if (rawName != null && !rawName.isBlank()) candidates.add(rawName.trim());

        String cleanName = decodedName != null ? decodedName.trim() : "";
        if (!cleanName.isEmpty()) {
            if (cleanName.contains(":")) {
                candidates.add(cleanName.replace(":", "_"));
                candidates.add(cleanName.replace(":", ""));
                candidates.add(cleanName.replace(":", "%3A"));
            }

            String noDelimSpaces = cleanName.replaceAll("([/_\\-])\\s+", "$1").replaceAll("\\s+([/_\\-])", "$1");
            candidates.add(noDelimSpaces);
            candidates.add(noDelimSpaces.replaceAll("[/\\\\]", "_"));
            candidates.add(noDelimSpaces.replace("_", "/"));
            candidates.add(noDelimSpaces.replace("_", "-"));
            candidates.add(noDelimSpaces.replace("-", "_"));

            String noSpaces = cleanName.replaceAll("\\s+", "");
            candidates.add(noSpaces);
            candidates.add(noSpaces.replaceAll("[/\\\\]", "_"));
            candidates.add(noSpaces.replace("_", "/"));

            candidates.add(cleanName.replaceAll("[/\\\\]", "_"));
            candidates.add(cleanName.replace("_", "/"));
            candidates.add(cleanName.replace("_", "-"));
            candidates.add(cleanName.replace("-", "_"));
        }
        return candidates;
    }

    private byte[] downloadFromAccountsAndContainers(
            java.util.List<String> connStrings,
            java.util.List<String> containers,
            java.util.Collection<String> candidates,
            boolean allowTokenFuzzySearch,
            String originalName) {
        for (String conn : connStrings) {
            try {
                BlobServiceClient serviceClient = new BlobServiceClientBuilder()
                        .connectionString(conn)
                        .buildClient();
                for (String cName : containers) {
                    try {
                        BlobContainerClient container = serviceClient.getBlobContainerClient(cName);
                        if (container == null || !container.exists()) continue;

                        for (String cand : candidates) {
                            if (cand == null || cand.isBlank()) continue;
                            try {
                                BlobClient client = container.getBlobClient(cand);
                                if (client.exists()) {
                                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                                    client.download(out);
                                    byte[] bytes = out.toByteArray();
                                    if (bytes.length > 0) {
                                        log.info("Resolved Azure blob '{}' from container '{}' ({} bytes)", cand, cName, bytes.length);
                                        return bytes;
                                    }
                                }
                            } catch (Exception candEx) {
                                log.debug("Candidate '{}' check failed in '{}': {}", cand, cName, candEx.getMessage());
                            }
                        }

                        if (allowTokenFuzzySearch) {
                            byte[] fuzzyBytes = tryTokenFuzzySearch(container, originalName);
                            if (fuzzyBytes != null) {
                                return fuzzyBytes;
                            }
                        }
                    } catch (Exception containerEx) {
                        log.debug("Lookup failed in container '{}' for '{}': {}", cName, originalName, containerEx.getMessage());
                    }
                }
            } catch (Exception connEx) {
                log.debug("Could not access Azure account for '{}': {}", originalName, connEx.getMessage());
            }
        }
        return null;
    }

    private byte[] tryTcPrefixLookup(
            java.util.List<String> connStrings,
            java.util.List<String> containers,
            String decodedName) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^(tc_[^_]*_.+)_\\d+\\.[a-zA-Z0-9]+$")
                .matcher(decodedName.trim());
        if (!m.find()) {
            return null;
        }
        String basePrefix = m.group(1) + "_";
        java.util.Set<String> prefixes = new java.util.LinkedHashSet<>();
        prefixes.add(basePrefix);
        if (basePrefix.contains(":")) {
            prefixes.add(basePrefix.replace(":", "_"));
            prefixes.add(basePrefix.replace(":", ""));
            prefixes.add(basePrefix.replace(":", "%3A"));
        }

        for (String conn : connStrings) {
            try {
                BlobServiceClient serviceClient = new BlobServiceClientBuilder().connectionString(conn).buildClient();
                for (String cName : containers) {
                    try {
                        BlobContainerClient container = serviceClient.getBlobContainerClient(cName);
                        if (container == null || !container.exists()) continue;
                        for (String prefix : prefixes) {
                            for (com.azure.storage.blob.models.BlobItem item : container.listBlobs(
                                    new com.azure.storage.blob.models.ListBlobsOptions().setPrefix(prefix), null)) {
                                String bName = item.getName();
                                if (bName != null) {
                                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                                    container.getBlobClient(bName).download(out);
                                    byte[] bytes = out.toByteArray();
                                    if (bytes.length > 0) {
                                        log.info("Resolved TC blob '{}' via prefix '{}' in container '{}'", bName, prefix, cName);
                                        return bytes;
                                    }
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private byte[] tryTokenFuzzySearch(BlobContainerClient container, String fileName) {
        try {
            String cleanName = fileName.trim();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([A-Za-z0-9]+-[0-9]+)").matcher(cleanName);
            String callToken = m.find() ? m.group(1).toLowerCase() : null;
            if (callToken == null) {
                java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("([0-9]{7,12})").matcher(cleanName);
                if (m2.find()) callToken = m2.group(1);
            }
            if (callToken == null) return null;

            for (com.azure.storage.blob.models.BlobItem blobItem : container.listBlobs()) {
                String bName = blobItem.getName();
                if (bName != null && bName.toLowerCase().endsWith(".pdf")) {
                    String normalizedBlobName = bName.toLowerCase().replaceAll("\\s+", "");
                    if (normalizedBlobName.contains(callToken)) {
                        BlobClient altClient = container.getBlobClient(bName);
                        if (altClient.exists()) {
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            altClient.download(out);
                            log.info("Found Azure blob '{}' matching token '{}' for requested '{}'", bName, callToken, fileName);
                            return out.toByteArray();
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Fuzzy search in Azure container for '{}' failed: {}", fileName, ex.getMessage());
        }
        return null;
    }

    private byte[] tryReadFromLocalStorage(java.util.Collection<String> candidates) {
        java.util.List<String> dirs = java.util.List.of("uploads/certificates", "uploads", "uploads/inspection_images");
        for (String cand : candidates) {
            if (cand == null || cand.isBlank()) continue;
            String leaf = new java.io.File(cand).getName();
            if (leaf.isBlank()) continue;
            for (String dir : dirs) {
                try {
                    java.io.File localF = new java.io.File(dir, leaf);
                    if (localF.exists() && localF.isFile()) {
                        log.info("Serving file from local storage: {}", localF.getAbsolutePath());
                        return java.nio.file.Files.readAllBytes(localF.toPath());
                    }
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private byte[] tryDirectHttpDownload(String rawUrl) {
        try {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URI(rawUrl).toURL().openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(15000);
            if (conn.getResponseCode() == 200) {
                try (java.io.InputStream in = conn.getInputStream()) {
                    byte[] bytes = in.readAllBytes();
                    if (bytes.length > 0) {
                        String head = new String(bytes, 0, Math.min(bytes.length, 64), java.nio.charset.StandardCharsets.UTF_8);
                        if (!head.contains("<Error>") && !head.contains("<?xml")) {
                            log.info("Downloaded file directly from blob URL ({} bytes)", bytes.length);
                            return bytes;
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Direct HTTP stream from '{}' failed: {}", rawUrl, e.getMessage());
        }
        return null;
    }

    /**
     * Downloads a file from a specific Azure Blob Storage container as byte array.
     * Used by the image proxy endpoint to serve inspection images
     * from ercinspectionimages-uat container (which has public access disabled).
     *
     * @param fileName  The blob file name (e.g. ER_03090004_abc123.jpg)
     * @param targetContainerName  The container name to fetch from
     * @return byte array of the file content
     */
    public byte[] downloadFileFromContainer(String fileName, String targetContainerName) {
        // 1. Check local file fallback first
        try {
            java.io.File localFile = new java.io.File("uploads/inspection_images/" + fileName);
            if (localFile.exists()) {
                log.info("Serving image from local storage: {}", localFile.getAbsolutePath());
                return java.nio.file.Files.readAllBytes(localFile.toPath());
            }
        } catch (Exception localEx) {
            log.warn("Error reading from local uploads: {}", localEx.getMessage());
        }

        // 2. Download from Azure - test across all available connection strings (PROD, UAT, Primary)
        java.util.List<String> connStrings = new java.util.ArrayList<>();
        if (connectionString != null && !connectionString.trim().isEmpty()) {
            connStrings.add(connectionString.trim());
        }
        if (uatConnectionString != null && !uatConnectionString.trim().isEmpty() && !connStrings.contains(uatConnectionString.trim())) {
            connStrings.add(uatConnectionString.trim());
        }
        if (prodConnectionString != null && !prodConnectionString.trim().isEmpty() && !connStrings.contains(prodConnectionString.trim())) {
            connStrings.add(prodConnectionString.trim());
        }

        for (String conn : connStrings) {
            try {
                BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                        .connectionString(conn)
                        .buildClient();
                BlobContainerClient targetContainer = blobServiceClient.getBlobContainerClient(targetContainerName);
                if (targetContainer != null && targetContainer.exists()) {
                    BlobClient blobClient = targetContainer.getBlobClient(fileName);
                    if (blobClient != null && blobClient.exists()) {
                        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                        blobClient.download(outputStream);
                        log.info("Downloaded image {} from container {} via Azure ({} bytes)",
                                fileName, targetContainerName, outputStream.size());
                        return outputStream.toByteArray();
                    }
                }
            } catch (Exception e) {
                log.debug("Could not download image {} from container {} with connection string: {}",
                        fileName, targetContainerName, e.getMessage());
            }
        }

        throw new RuntimeException("Image not found in container '" + targetContainerName + "': " + fileName);
    }






    public String getCertificatePath(String callNumber) {

        CertificateStorage storage =
                certificateStorageRepository
                        .findByIcNumber(callNumber)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Certificate not found"
                                )
                        );

        return "/api/certificates/view/" +
                callNumber +
                ".pdf";
    }

    public ResponseEntity<byte[]> openCertificate(
            String callNumber) {

        try {

            Optional<CertificateStorage> storageOpt = certificateStorageRepository.findByCallNumber(callNumber);
            if (storageOpt.isEmpty()) {
                storageOpt = certificateStorageRepository.findByIcNumber(callNumber);
            }
            if (storageOpt.isEmpty() && callNumber != null && callNumber.endsWith(".pdf")) {
                String clean = callNumber.substring(0, callNumber.length() - 4);
                storageOpt = certificateStorageRepository.findByCallNumber(clean);
                if (storageOpt.isEmpty()) {
                    storageOpt = certificateStorageRepository.findByIcNumber(clean);
                }
            }
            CertificateStorage storage = storageOpt.orElseThrow(() ->
                    new RuntimeException("Certificate not found for: " + callNumber)
            );

            byte[] pdfBytes;
            try {
                pdfBytes = downloadFile(storage.getFileName());
            } catch (Exception byName) {
                // stored file name may not match the blob: read through the stored blob URL with the server key
                if (storage.getBlobUrl() == null || storage.getBlobUrl().isBlank()) throw byName;
                pdfBytes = downloadFile(storage.getBlobUrl().trim());
            }

            return ResponseEntity.ok()
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            "inline; filename=" +
                                    storage.getFileName()
                    )
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(pdfBytes.length)
                    .body(pdfBytes);

        } catch (Exception e) {

            log.error(
                    "Failed to open certificate for {} : {}",
                    callNumber,
                    e.getMessage(),
                    e
            );

            return ResponseEntity.internalServerError()
                    .build();
        }
    }

    /**
     * Finds the direct Azure Blob URL for an inspection call document or annexure in the target container.
     */
    public String findBlobUrlByCallToken(String targetContainerName, String callToken) {
        if (callToken == null || callToken.trim().isEmpty() || isLocalOrInvalidAzure()) {
            return null;
        }
        String clean = callToken.trim();
        if (clean.toLowerCase().endsWith(".pdf")) {
            clean = clean.substring(0, clean.length() - 4).trim();
        }
        String sanitized = clean.replaceAll("[^a-zA-Z0-9_-]", "_");

        try {
            BlobContainerClient container = getContainerClient(targetContainerName);
            if (!container.exists()) {
                return null;
            }

            // 1. Direct candidate files
            String[] directCandidates = {
                clean + ".pdf",
                sanitized + ".pdf",
                clean,
                sanitized
            };
            for (String cand : directCandidates) {
                BlobClient bc = container.getBlobClient(cand);
                if (bc.exists()) {
                    return bc.getBlobUrl();
                }
            }

            // 2. Candidate prefixes commonly used in sarthi-uploads (e.g. erc/EP_0903260001/)
            String[] prefixCandidates = {
                "erc/" + sanitized + "/",
                "erc/" + clean + "/",
                "sleeper/" + sanitized + "/",
                "sleeper/" + clean + "/",
                "railpad/" + sanitized + "/",
                "railpad/" + clean + "/",
                sanitized + "/",
                clean + "/"
            };

            for (String pfx : prefixCandidates) {
                for (com.azure.storage.blob.models.BlobItem item : container.listBlobs(new com.azure.storage.blob.models.ListBlobsOptions().setPrefix(pfx), null)) {
                    if (item.getName() != null && item.getName().toLowerCase().endsWith(".pdf")) {
                        return container.getBlobClient(item.getName()).getBlobUrl();
                    }
                }
            }

            // 3. Substring matching in container if token is long enough
            if (clean.length() >= 6) {
                String tokenLower = clean.toLowerCase();
                String sanitizedLower = sanitized.toLowerCase();
                for (com.azure.storage.blob.models.BlobItem item : container.listBlobs()) {
                    String bName = item.getName();
                    if (bName != null && bName.toLowerCase().endsWith(".pdf")) {
                        String bLower = bName.toLowerCase();
                        if (bLower.contains(tokenLower) || bLower.contains(sanitizedLower)) {
                            return container.getBlobClient(bName).getBlobUrl();
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Error finding blob URL for token '{}' in container '{}': {}", callToken, targetContainerName, e.getMessage());
        }
        return null;
    }

    public String findBlobUrlByCallToken(String callToken) {
        return findBlobUrlByCallToken("sarthi-uploads", callToken);
    }

    public String findBlobNameByCallToken(String targetContainerName, String callToken) {
        if (callToken == null || callToken.trim().isEmpty() || isLocalOrInvalidAzure()) {
            return null;
        }
        String clean = callToken.trim();
        if (clean.toLowerCase().endsWith(".pdf")) {
            clean = clean.substring(0, clean.length() - 4).trim();
        }
        String sanitized = clean.replaceAll("[^a-zA-Z0-9_-]", "_");

        try {
            BlobContainerClient container = getContainerClient(targetContainerName);
            if (!container.exists()) {
                return null;
            }

            String[] directCandidates = {
                clean + ".pdf",
                sanitized + ".pdf",
                clean,
                sanitized
            };
            for (String cand : directCandidates) {
                BlobClient bc = container.getBlobClient(cand);
                if (bc.exists()) {
                    return cand;
                }
            }

            String[] prefixCandidates = {
                "erc/" + sanitized + "/",
                "erc/" + clean + "/",
                "sleeper/" + sanitized + "/",
                "sleeper/" + clean + "/",
                "railpad/" + sanitized + "/",
                "railpad/" + clean + "/",
                sanitized + "/",
                clean + "/"
            };

            for (String pfx : prefixCandidates) {
                for (com.azure.storage.blob.models.BlobItem item : container.listBlobs(new com.azure.storage.blob.models.ListBlobsOptions().setPrefix(pfx), null)) {
                    if (item.getName() != null && item.getName().toLowerCase().endsWith(".pdf")) {
                        return item.getName();
                    }
                }
            }

            if (clean.length() >= 6) {
                String tokenLower = clean.toLowerCase();
                String sanitizedLower = sanitized.toLowerCase();
                for (com.azure.storage.blob.models.BlobItem item : container.listBlobs()) {
                    String bName = item.getName();
                    if (bName != null && bName.toLowerCase().endsWith(".pdf")) {
                        String bLower = bName.toLowerCase();
                        if (bLower.contains(tokenLower) || bLower.contains(sanitizedLower)) {
                            return bName;
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Error finding blob name for token '{}' in container '{}': {}", callToken, targetContainerName, e.getMessage());
        }
        return null;
    }

    public String findBlobNameByCallToken(String callToken) {
        return findBlobNameByCallToken("sarthi-uploads", callToken);
    }
}
