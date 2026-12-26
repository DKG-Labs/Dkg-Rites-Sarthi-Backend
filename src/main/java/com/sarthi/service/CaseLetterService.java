package com.sarthi.service;

import com.sarthi.entity.certificate.CaseLetterDocument;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface CaseLetterService {

    Map<String, Object> getCallDocumentsMetadata(String callNo, String moduleType);

    byte[] mergePdfs(List<byte[]> pdfByteList);

    byte[] mergeUploadedFiles(List<MultipartFile> files);

    /** Merged PDF with lighter page images, for the on-screen preview only. */
    byte[] mergeUploadedFilesForPreview(List<MultipartFile> files);

    CaseLetterDocument saveCaseLetter(
            List<MultipartFile> files,
            String callNo,
            String icNumber,
            String moduleType,
            String stage,
            String uploadedBy
    );

    /**
     * E-sign flow, step 1: merge + compress exactly as saving does, without storing.
     * Returns pdfBase64, totalPages and icPages (pages of the Inspection Certificate file, which is not signed again).
     */
    Map<String, Object> prepareCaseLetterForSign(List<MultipartFile> files);

    /** E-sign flow, step 2: store the digitally signed case letter as received (no merge / compression). */
    CaseLetterDocument saveSignedCaseLetter(
            MultipartFile signedFile,
            String callNo,
            String icNumber,
            String moduleType,
            String stage,
            String uploadedBy,
            int mergedDocCount
    );

    CaseLetterDocument getLatestCaseLetter(String callNo);

    byte[] getCaseLetterPdf(Long id);

    byte[] getLatestCaseLetterPdf(String callNo);

    boolean deleteCaseLetter(String callNo, String requestedBy);

    boolean deleteCaseLetterById(Long id, String requestedBy);
}
