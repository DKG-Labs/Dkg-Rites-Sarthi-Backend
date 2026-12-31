package com.sarthi.service.Impl;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.sarthi.entity.certificate.CaseLetterDocument;
import com.sarthi.repository.certificate.CaseLetterDocumentRepository;
import com.sarthi.repository.certificate.CertificateStorageRepository;
import com.sarthi.service.CaseLetterService;
import com.sarthi.service.PdfCompressionService;
import com.sarthi.service.VendorInspectionCallService;
import com.sarthi.util.BlobFolderResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdfwriter.compress.CompressParameters;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
@Slf4j
public class CaseLetterServiceImpl implements CaseLetterService {

    @Value("${azure.storage.connection-string}")
    private String connectionString;

    // Case letter compression (defaults apply when not set; no application.properties change needed)
    @Value("${pdf.compression.case-letter.enabled:true}")
    private boolean caseLetterCompressEnabled;

    @Value("${pdf.compression.case-letter.max-image-width:1240}")
    private int caseLetterMaxImageWidth;

    @Value("${pdf.compression.case-letter.jpeg-quality:0.70}")
    private float caseLetterJpegQuality;

    @Value("${azure.storage.case-letter-container-name:sarthi-case-letter}")
    private String caseLetterContainerName;

    private BlobContainerClient containerClient;

    @Autowired
    private CaseLetterDocumentRepository caseLetterDocumentRepository;

    @Autowired
    private CertificateStorageRepository certificateStorageRepository;

    @Autowired
    private VendorInspectionCallService vendorInspectionCallService;

    @Autowired
    private PdfCompressionService pdfCompressionService;

    private synchronized BlobContainerClient getContainerClient() {
        if (containerClient == null) {
            BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                    .connectionString(connectionString)
                    .buildClient();
            String effectiveContainer = (caseLetterContainerName != null && !caseLetterContainerName.isBlank())
                    ? caseLetterContainerName.trim()
                    : "sarthi-case-letter";
            try {
                containerClient = blobServiceClient.getBlobContainerClient(effectiveContainer);
                if (!containerClient.exists()) {
                    containerClient = blobServiceClient.createBlobContainer(effectiveContainer);
                }
            } catch (Exception e) {
                log.warn("Could not check/create container {}, will try on demand: {}", effectiveContainer, e.getMessage());
                containerClient = blobServiceClient.getBlobContainerClient(effectiveContainer);
            }
        }
        return containerClient;
    }

    @Override
    public Map<String, Object> getCallDocumentsMetadata(String callNo, String moduleType) {
        Map<String, Object> result = new HashMap<>();
        if (callNo == null || callNo.trim().isEmpty()) {
            return result;
        }

        String cleanCallNo = callNo.trim();
        result.put("callNo", cleanCallNo);
        result.put("moduleType", moduleType);

        // 1. Check if Case Letter was already saved
        Optional<CaseLetterDocument> savedDocOpt = findActiveCaseLetter(cleanCallNo);
        if (savedDocOpt.isPresent()) {
            CaseLetterDocument doc = savedDocOpt.get();
            Map<String, Object> savedMeta = new HashMap<>();
            savedMeta.put("id", doc.getId());
            savedMeta.put("originalFileName", doc.getOriginalFileName());
            savedMeta.put("blobFileName", doc.getBlobFileName());
            savedMeta.put("blobUrl", doc.getBlobUrl());
            savedMeta.put("fileSizeCompressed", doc.getFileSizeCompressed());
            savedMeta.put("fileSizeOriginal", doc.getFileSizeOriginal());
            savedMeta.put("uploadedAt", doc.getUploadedAt());
            savedMeta.put("uploadedBy", doc.getUploadedBy());
            savedMeta.put("stage", doc.getStage());
            result.put("existingCaseLetter", savedMeta);
        } else {
            result.put("existingCaseLetter", null);
        }

        // 2. Check IC availability
        boolean icAvailable = certificateStorageRepository.findByIcNumber(cleanCallNo).isPresent()
                || certificateStorageRepository.findByCallNumber(cleanCallNo).isPresent();
        result.put("isIcAvailable", icAvailable);

        // 3. Check TC availability for ER calls
        boolean tcAvailable = false;
        if (cleanCallNo.startsWith("ER-") || cleanCallNo.startsWith("ER_") || cleanCallNo.contains("ER")) {
            try {
                byte[] tcBytes = vendorInspectionCallService.getTcDocsByCallNo(cleanCallNo);
                tcAvailable = (tcBytes != null && tcBytes.length > 0);
            } catch (Exception ignored) {
                tcAvailable = false;
            }
        }
        result.put("isTcAvailable", tcAvailable);

        return result;
    }

    @Override
    public byte[] mergePdfs(List<byte[]> pdfByteList) {
        if (pdfByteList == null || pdfByteList.isEmpty()) {
            throw new IllegalArgumentException("No PDF files provided to merge");
        }

        List<File> tempFiles = new ArrayList<>();
        File tempOutputFile = null;
        try {
            tempOutputFile = File.createTempFile("merged_out_", ".pdf");
            PDFMergerUtility merger = new PDFMergerUtility();
            merger.setIgnoreAcroFormErrors(true);
            merger.setDestinationFileName(tempOutputFile.getAbsolutePath());
            int validDocCount = 0;

            for (byte[] bytes : pdfByteList) {
                if (bytes != null && bytes.length > 0) {
                    File tempFile = File.createTempFile("merge_src_", ".pdf");
                    tempFiles.add(tempFile);
                    try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                        fos.write(bytes);
                    }
                    merger.addSource(tempFile);
                    validDocCount++;
                }
            }

            if (validDocCount == 0) {
                throw new IllegalArgumentException("All provided PDF files were empty or invalid");
            }

            try {
                merger.mergeDocuments(org.apache.pdfbox.io.IOUtils.createTempFileOnlyStreamCache(), CompressParameters.DEFAULT_COMPRESSION);
                byte[] mergedBytes = Files.readAllBytes(tempOutputFile.toPath());
                log.info("Merged {} PDF documents successfully using temp disk cache. Output size: {} bytes", validDocCount, mergedBytes.length);
                return mergedBytes;
            } catch (Exception mergeEx) {
                log.warn("mergeDocuments via temp cache failed ({}), attempting fallback in-memory merge...", mergeEx.getMessage());
                return fallbackMergePdfs(pdfByteList);
            }
        } catch (Exception e) {
            log.error("Error merging PDFs: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to merge PDF documents: " + e.getMessage(), e);
        } finally {
            if (tempOutputFile != null && tempOutputFile.exists()) {
                try {
                    tempOutputFile.delete();
                } catch (Exception ignored) {}
            }
            for (File tempFile : tempFiles) {
                try {
                    if (tempFile.exists()) {
                        tempFile.delete();
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    private byte[] fallbackMergePdfs(List<byte[]> pdfByteList) {
        try (PDDocument mergedDoc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int count = 0;
            for (byte[] bytes : pdfByteList) {
                if (bytes != null && bytes.length > 0) {
                    try (PDDocument sourceDoc = Loader.loadPDF(new RandomAccessReadBuffer(bytes))) {
                        for (PDPage page : sourceDoc.getPages()) {
                            mergedDoc.addPage(page);
                        }
                        count++;
                    } catch (Exception ex) {
                        log.error("Failed to append PDF bytes in fallback: {}", ex.getMessage());
                    }
                }
            }
            if (count == 0) {
                throw new IllegalArgumentException("All provided PDF files were empty or invalid in fallback");
            }
            mergedDoc.save(out, CompressParameters.DEFAULT_COMPRESSION);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Fallback merge failed: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] mergeUploadedFilesForPreview(List<MultipartFile> files) {
        // Same merge as saving, then a lighter copy for viewing; the saved case letter keeps full quality
        byte[] merged = mergeUploadedFiles(files);
        byte[] preview = pdfCompressionService.compressForPreview(merged);
        log.info("Case letter preview: merged {} bytes, sent {} bytes", merged.length, preview.length);
        return preview;
    }

    @Override
    public byte[] mergeUploadedFiles(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("No files uploaded for merging");
        }

        List<byte[]> byteList = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
                String contentType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

                // 1. Strictly enforce PDF format
                if (!filename.endsWith(".pdf") && !contentType.equals("application/pdf")) {
                    throw new IllegalArgumentException("Only PDF format (.pdf) is allowed. Invalid file: " + file.getOriginalFilename());
                }

                // File size validation removed per requirements

                try {
                    byte[] fileBytes = file.getBytes();
                    if (fileBytes.length >= 4) {
                        String header = new String(fileBytes, 0, Math.min(fileBytes.length, 1024), java.nio.charset.StandardCharsets.ISO_8859_1);
                        if (!header.contains("%PDF-")) {
                            if (header.contains("<Error>") || header.contains("<?xml") || header.contains("<html")) {
                                throw new IllegalArgumentException(String.format("File '%s' is not a valid PDF (received an XML/HTML storage error response instead).", file.getOriginalFilename()));
                            }
                            throw new IllegalArgumentException(String.format("File '%s' is not a valid PDF document (missing PDF header).", file.getOriginalFilename()));
                        }
                    }
                    byteList.add(fileBytes);
                } catch (IOException e) {
                    throw new RuntimeException("Failed to read file: " + file.getOriginalFilename(), e);
                }
            }
        }

        return mergePdfs(byteList);
    }

    @Override
    @Transactional
    public CaseLetterDocument saveCaseLetter(
            List<MultipartFile> files,
            String callNo,
            String icNumber,
            String moduleType,
            String stage,
            String uploadedBy
    ) {
        if (callNo == null || callNo.trim().isEmpty()) {
            throw new IllegalArgumentException("Call Number is required");
        }
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("At least one document file is required to generate Case Letter");
        }

        String cleanCallNo = callNo.trim();
        String normalizedModule = (moduleType != null ? moduleType.trim().toUpperCase() : "ERC");
        String effectiveStage = resolveStage(cleanCallNo, normalizedModule, stage);

        // 1. Calculate total uncompressed size of all input files
        long originalInputSize = 0L;
        for (MultipartFile f : files) {
            if (f != null && !f.isEmpty()) {
                originalInputSize += f.getSize();
            }
        }

        // 2. Merge all input PDFs
        byte[] mergedBytes = mergeUploadedFiles(files);
        byte[] compressedBytes = compressForStorage(mergedBytes);
        log.info("Case letter {}: merged {} bytes, stored {} bytes", cleanCallNo, mergedBytes.length, compressedBytes.length);
        long originalSize = originalInputSize > 0 ? originalInputSize : mergedBytes.length;
        return storeCaseLetter(compressedBytes, cleanCallNo, icNumber, normalizedModule, effectiveStage, uploadedBy,
                originalSize, files.size());
    }

    @Override
    public Map<String, Object> prepareCaseLetterForSign(List<MultipartFile> files) {
        // Step timings in the log, to see where a slow e-sign save spends its time (merge vs compression)
        long t0 = System.currentTimeMillis();
        long inBytes = files == null ? 0 : files.stream().filter(Objects::nonNull).mapToLong(MultipartFile::getSize).sum();
        byte[] merged = mergeUploadedFiles(files);
        long tMerged = System.currentTimeMillis();
        // Fields of the merged documents (e.g. the e-signed IC's signature field "BSS-<date><no>") get unique names,
        // so the signing app's new field for this case letter never clashes with one (PKI error PE-99)
        byte[] compressed = renameExistingFormFields(compressForStorage(merged));
        long tCompressed = System.currentTimeMillis();
        int totalPages = pageCount(compressed);
        log.info("Case letter prepare-sign: {} files {} MB, merge {} ms -> {} MB, compress {} ms -> {} MB, {} pages",
                files == null ? 0 : files.size(), String.format("%.1f", inBytes / 1048576.0), tMerged - t0,
                String.format("%.1f", merged.length / 1048576.0), tCompressed - tMerged,
                String.format("%.1f", compressed.length / 1048576.0), totalPages);
        // Walk the files in merge order (top-to-bottom or bottom-to-top, as the IE chose): every page except
        // the Inspection Certificate's own pages gets the signature
        List<Integer> signPages = new ArrayList<>();
        int page = 0;
        int icPages = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            int count = pageCount(readBytes(file));
            boolean isIc = IC_FILE.matcher(Objects.toString(file.getOriginalFilename(), "")).matches();
            for (int i = 1; i <= count; i++) {
                if (!isIc && page + i <= totalPages) signPages.add(page + i);
            }
            if (isIc) icPages += count;
            page += count;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pdfBase64", Base64.getEncoder().encodeToString(compressed));
        out.put("totalPages", totalPages);
        out.put("icPages", icPages);
        out.put("signPages", signPages);
        float[] min = smallestPageSize(compressed, signPages);
        out.put("minPageWidth", min[0]);
        out.put("minPageHeight", min[1]);
        return out;
    }

    // Case-letter file names are <order>_<srNo>_<KEY>.pdf. Not signed again: this call's IC (key "IC") and the
    // linked RM / Process ICs (IC_RM, IC_PROCESS), which are already signed on their own calls.
    // ANNEXURE_TO_IC and every other document are signed.
    private static final java.util.regex.Pattern IC_FILE =
            java.util.regex.Pattern.compile("^\\d+_\\d+_(IC|IC_RM|IC_PROCESS)\\.pdf$", java.util.regex.Pattern.CASE_INSENSITIVE);

    @Override
    @Transactional
    public CaseLetterDocument saveSignedCaseLetter(MultipartFile signedFile, String callNo, String icNumber,
                                                   String moduleType, String stage, String uploadedBy, int mergedDocCount) {
        if (callNo == null || callNo.trim().isEmpty()) {
            throw new IllegalArgumentException("Call Number is required");
        }
        if (signedFile == null || signedFile.isEmpty()) {
            throw new IllegalArgumentException("Signed case letter file is required");
        }
        byte[] bytes = readBytes(signedFile);
        String head = new String(bytes, 0, Math.min(bytes.length, 1024), java.nio.charset.StandardCharsets.ISO_8859_1);
        if (!head.contains("%PDF-")) {
            throw new IllegalArgumentException("Signed case letter is not a valid PDF");
        }
        String cleanCallNo = callNo.trim();
        String normalizedModule = (moduleType != null ? moduleType.trim().toUpperCase() : "ERC");
        String effectiveStage = resolveStage(cleanCallNo, normalizedModule, stage);
        log.info("Signed case letter {}: stored {} bytes as received", cleanCallNo, bytes.length);
        // Stored byte-for-byte: any rewrite would break the digital signature
        return storeCaseLetter(bytes, cleanCallNo, icNumber, normalizedModule, effectiveStage, uploadedBy,
                bytes.length, Math.max(mergedDocCount, 1));
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new RuntimeException("Failed to read file: " + file.getOriginalFilename(), e);
        }
    }

    /**
     * Smallest width and height (pt) among the pages to be signed, so the signature box fits on every one of them.
     * A rotated page counts both ways round, because the signer may place the box on either orientation.
     */
    private static float[] smallestPageSize(byte[] pdf, List<Integer> pages) {
        try (PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(pdf))) {
            float minW = Float.MAX_VALUE;
            float minH = Float.MAX_VALUE;
            for (int pageNo : pages) {
                PDPage page = doc.getPage(pageNo - 1);
                float w = page.getCropBox().getWidth();
                float h = page.getCropBox().getHeight();
                int rotation = ((page.getRotation() % 360) + 360) % 360;
                if (rotation == 90 || rotation == 270) {
                    minW = Math.min(minW, Math.min(w, h));
                    minH = Math.min(minH, Math.min(w, h));
                } else {
                    minW = Math.min(minW, w);
                    minH = Math.min(minH, h);
                }
            }
            return new float[]{minW, minH};
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read PDF page sizes: " + e.getMessage());
        }
    }

    /**
     * Renames every form field of the PDF to "SARTHI-<n>-<old name>" (only the field name; pages, stamps and
     * appearance stay as they are). Returns the input unchanged when it has no fields or can't be processed.
     */
    private static byte[] renameExistingFormFields(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(pdf))) {
            org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm form = doc.getDocumentCatalog().getAcroForm();
            if (form == null || form.getFields().isEmpty()) {
                return pdf;
            }
            int n = 0;
            for (org.apache.pdfbox.pdmodel.interactive.form.PDField field : form.getFields()) {
                String name = field.getPartialName();
                field.setPartialName("SARTHI-" + (++n) + "-" + (name == null ? "field" : name));
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(pdf.length);
            doc.save(out);
            log.info("Case letter prepare-sign: renamed {} existing form field(s) before e-sign", n);
            return out.toByteArray();
        } catch (Exception e) {
            log.warn("Case letter prepare-sign: could not rename form fields ({}), sending as is", e.getMessage());
            return pdf;
        }
    }

    private static int pageCount(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(pdf))) {
            return doc.getNumberOfPages();
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read PDF pages: " + e.getMessage());
        }
    }

    /** Case-letter compression used by save and by the e-sign preparation (same settings, same fallbacks). */
    private byte[] compressForStorage(byte[] mergedBytes) {
        // Compress the merged PDF: page images scaled to ~1240px (≈150 DPI on A4) and JPEG 0.70.
        //    Case-letter only (Correction Slips / IC Annexures keep their own setting). Safe rules: 1-bit scans
        //    untouched, images replaced only when smaller; the original is kept if compression doesn't help.
        byte[] compressedBytes;
        try {
            compressedBytes = caseLetterCompressEnabled
                    ? pdfCompressionService.compressForStorage(mergedBytes, caseLetterMaxImageWidth, caseLetterJpegQuality)
                    : pdfCompressionService.compressPdf(mergedBytes);
        } catch (Exception e) {
            log.warn("Case letter compression failed, saving uncompressed: {}", e.getMessage());
            compressedBytes = mergedBytes;
        }
        if (compressedBytes == null || compressedBytes.length == 0 || compressedBytes.length >= mergedBytes.length) {
            compressedBytes = mergedBytes;
        }
        return compressedBytes;
    }

    /** Uploads the final case letter bytes, supersedes the previous active one and records the new version. */
    private CaseLetterDocument storeCaseLetter(byte[] compressedBytes, String cleanCallNo, String icNumber,
                                               String normalizedModule, String effectiveStage, String uploadedBy,
                                               long originalSize, int mergedDocCount) {
        long compressedSize = compressedBytes.length;

        // 3. Resolve folder structure: ERC -> erc/ER, erc/EP, erc/EF; Sleeper -> sleeper/SF; Railpad -> railpad/RPP, railpad/RPF
        String folderPrefix = resolveCaseLetterFolder(cleanCallNo, normalizedModule, effectiveStage);
        String sanitizedCallNo = cleanCallNo.replaceAll("[^a-zA-Z0-9_-]", "_");
        String fileName = String.format("Case_Letter_%s_%d.pdf", sanitizedCallNo, System.currentTimeMillis());
        String blobPath = String.format("%s/%s/%s", folderPrefix, sanitizedCallNo, fileName);

        // 4. Upload to Azure Blob Storage container (sarthi-case-letter)
        String blobUrl;
        try {
            BlobContainerClient client = getContainerClient();
            BlobClient blobClient = client.getBlobClient(blobPath);
            blobClient.upload(new ByteArrayInputStream(compressedBytes), compressedBytes.length, true);
            blobUrl = blobClient.getBlobUrl();
            log.info("Successfully uploaded Case Letter to Azure Blob: {}", blobUrl);
        } catch (Exception e) {
            log.warn("Azure upload failed, saving to local storage: {}", e.getMessage());
            blobUrl = saveToLocal(blobPath, compressedBytes);
        }

        // 5. Deactivate previous active Case Letter for this call (if any)
        List<CaseLetterDocument> existing = caseLetterDocumentRepository.findByCallNoAndStatus(cleanCallNo, "ACTIVE");
        if (existing != null && !existing.isEmpty()) {
            for (CaseLetterDocument oldDoc : existing) {
                oldDoc.setStatus("SUPERSEDED");
            }
            caseLetterDocumentRepository.saveAll(existing);
        }

        // 6. Save CaseLetterDocument record
        CaseLetterDocument doc = CaseLetterDocument.builder()
                .callNo(cleanCallNo)
                .icNumber(icNumber != null && !icNumber.trim().isEmpty() ? icNumber.trim() : null)
                .moduleType(normalizedModule)
                .stage(effectiveStage)
                .originalFileName(fileName)
                .blobFileName(blobPath)
                .blobUrl(blobUrl)
                .fileSizeOriginal(originalSize)
                .fileSizeCompressed(compressedSize)
                .contentType("application/pdf")
                .mergedDocCount(mergedDocCount)
                .uploadedBy(uploadedBy != null && !uploadedBy.isBlank() ? uploadedBy.trim() : "Inspecting Engineer")
                .status("ACTIVE")
                .build();

        return caseLetterDocumentRepository.save(doc);
    }

    private Optional<CaseLetterDocument> findActiveCaseLetter(String callNo) {
        if (callNo == null || callNo.isBlank()) return Optional.empty();
        String clean = callNo.trim();
        if (clean.toLowerCase().endsWith(".pdf")) {
            clean = clean.substring(0, clean.length() - 4).trim();
        }
        Optional<CaseLetterDocument> docOpt =
                caseLetterDocumentRepository.findFirstByCallNoAndStatusOrderByUploadedAtDesc(clean, "ACTIVE");
        if (docOpt.isEmpty()) {
            docOpt = caseLetterDocumentRepository.findActiveByCallNoVariants(clean, "ACTIVE");
        }
        return docOpt;
    }

    @Override
    public CaseLetterDocument getLatestCaseLetter(String callNo) {
        if (callNo == null || callNo.trim().isEmpty()) {
            return null;
        }
        return findActiveCaseLetter(callNo).orElse(null);
    }

    @Override
    public byte[] getCaseLetterPdf(Long id) {
        CaseLetterDocument doc = caseLetterDocumentRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Case Letter not found with ID: " + id));
        return downloadBlobBytes(doc.getBlobFileName());
    }

    @Override
    public byte[] getLatestCaseLetterPdf(String callNo) {
        CaseLetterDocument doc = getLatestCaseLetter(callNo);
        if (doc == null) {
            throw new NoSuchElementException("No Case Letter found for call: " + callNo);
        }
        return downloadBlobBytes(doc.getBlobFileName());
    }

    private byte[] downloadBlobBytes(String blobPath) {
        if (blobPath == null || blobPath.isBlank()) {
            throw new IllegalArgumentException("Blob path is required");
        }

        // 1. Try Azure Blob Storage
        try {
            BlobContainerClient client = getContainerClient();
            BlobClient blobClient = client.getBlobClient(blobPath);
            if (blobClient.exists()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                blobClient.downloadStream(out);
                return out.toByteArray();
            }
        } catch (Exception e) {
            log.warn("Error downloading from Azure blob: {}", e.getMessage());
        }

        // 2. Fallback to Local Storage
        try {
            String sanitizedPath = blobPath.replaceAll("\\\\", "/");
            Path localFilePath = Paths.get(System.getProperty("user.dir"), "uploads", "case-letters", sanitizedPath);
            if (Files.exists(localFilePath)) {
                return Files.readAllBytes(localFilePath);
            }
        } catch (Exception e) {
            log.warn("Error reading local case letter fallback: {}", e.getMessage());
        }

        throw new RuntimeException("Case Letter file could not be retrieved: " + blobPath);
    }

    private String resolveStage(String callNo, String moduleType, String stageParam) {
        if (stageParam != null && !stageParam.isBlank()) {
            return stageParam.trim().toUpperCase();
        }
        String c = callNo.toUpperCase();
        if (c.startsWith("ER-") || c.startsWith("ER_") || c.contains("/ER-") || c.contains("_ER-")) return "ER";
        if (c.startsWith("EP-") || c.startsWith("EP_") || c.contains("/EP-") || c.contains("_EP-")) return "EP";
        if (c.startsWith("EF-") || c.startsWith("EF_") || c.contains("/EF-") || c.contains("_EF-")) return "EF";
        if (c.startsWith("SF") || c.startsWith("SL") || moduleType.contains("SLEEPER")) return "SF";
        if (c.startsWith("RPP")) return "RPP";
        if (c.startsWith("RPF")) return "RPF";
        return "EF";
    }

    private String resolveCaseLetterFolder(String callNo, String moduleType, String stage) {
        String m = (moduleType != null ? moduleType.trim().toUpperCase() : "");
        String s = (stage != null ? stage.trim().toUpperCase() : "");
        String c = (callNo != null ? callNo.trim().toUpperCase() : "");

        if (c.startsWith("SF") || s.equals("SF") || m.contains("SLEEPER")) {
            return "sleeper/SF";
        }
        if (c.startsWith("RPP") || s.equals("RPP")) {
            return "railpad/RPP";
        }
        if (c.startsWith("RPF") || s.equals("RPF") || m.contains("RAILPAD")) {
            return "railpad/RPF";
        }
        if (c.startsWith("ER-") || c.startsWith("ER_") || s.equals("ER")) {
            return "erc/ER";
        }
        if (c.startsWith("EP-") || c.startsWith("EP_") || s.equals("EP")) {
            return "erc/EP";
        }
        return "erc/EF";
    }

    @Override
    @Transactional
    public boolean deleteCaseLetter(String callNo, String requestedBy) {
        if (callNo == null || callNo.isBlank()) return false;
        String clean = callNo.trim();
        List<CaseLetterDocument> activeDocs = caseLetterDocumentRepository.findByCallNoAndStatus(clean, "ACTIVE");
        if (activeDocs == null || activeDocs.isEmpty()) {
            String alt1 = clean.replace("-", "/");
            activeDocs = caseLetterDocumentRepository.findByCallNoAndStatus(alt1, "ACTIVE");
        }
        if (activeDocs == null || activeDocs.isEmpty()) {
            String alt2 = clean.replace("/", "-");
            activeDocs = caseLetterDocumentRepository.findByCallNoAndStatus(alt2, "ACTIVE");
        }

        if (activeDocs == null || activeDocs.isEmpty()) {
            return false;
        }

        for (CaseLetterDocument doc : activeDocs) {
            doc.setStatus("DELETED");
            if (doc.getBlobFileName() != null) {
                try {
                    BlobContainerClient client = getContainerClient();
                    BlobClient blobClient = client.getBlobClient(doc.getBlobFileName());
                    if (blobClient.exists()) {
                        blobClient.delete();
                    }
                } catch (Exception e) {
                    log.warn("Could not delete blob {}: {}", doc.getBlobFileName(), e.getMessage());
                }
            }
        }
        caseLetterDocumentRepository.saveAll(activeDocs);
        log.info("Deleted Case Letter for callNo {} requested by {}", callNo, requestedBy);
        return true;
    }

    @Override
    @Transactional
    public boolean deleteCaseLetterById(Long id, String requestedBy) {
        if (id == null) return false;
        Optional<CaseLetterDocument> opt = caseLetterDocumentRepository.findById(id);
        if (opt.isEmpty()) return false;

        CaseLetterDocument doc = opt.get();
        doc.setStatus("DELETED");
        if (doc.getBlobFileName() != null) {
            try {
                BlobContainerClient client = getContainerClient();
                BlobClient blobClient = client.getBlobClient(doc.getBlobFileName());
                if (blobClient.exists()) {
                    blobClient.delete();
                }
            } catch (Exception e) {
                log.warn("Could not delete blob {}: {}", doc.getBlobFileName(), e.getMessage());
            }
        }
        caseLetterDocumentRepository.save(doc);
        log.info("Deleted Case Letter ID {} requested by {}", id, requestedBy);
        return true;
    }

    private String saveToLocal(String blobPath, byte[] data) {
        try {
            String sanitizedPath = blobPath.replaceAll("\\\\", "/");
            Path targetPath = Paths.get(System.getProperty("user.dir"), "uploads", "case-letters", sanitizedPath);
            File parentDir = targetPath.getParent().toFile();
            if (!parentDir.exists()) {
                parentDir.mkdirs();
            }
            try (FileOutputStream fos = new FileOutputStream(targetPath.toFile())) {
                fos.write(data);
            }
            return targetPath.toUri().toString();
        } catch (Exception e) {
            log.error("Failed to save case letter locally: {}", e.getMessage(), e);
            return "";
        }
    }
}
