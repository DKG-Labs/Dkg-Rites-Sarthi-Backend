package com.sarthi.SRailPad.calibration.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** DTOs for the Rail Pad plant calibration register. The vendor code is taken from the login, not from here. */
public final class RailCalibrationDtos {

    private RailCalibrationDtos() {}

    /** Whole register of one plant: save request and read response. */
    @Data
    public static class RegisterDto {
        private Long id;
        private String plantId;
        private String vendorCode;            // response only
        private String certificateFilePath;   // blob name from POST /upload (PDF or ZIP)
        private String certificateFileName;
        private String updatedBy;             // response only
        private LocalDateTime updatedDate;    // response only
        private List<ItemDto> items = new ArrayList<>();
    }

    /** One document / instrument / gauge. Documents and the gauge use serial no. as document no. */
    @Data
    public static class ItemDto {
        private Long id;
        private Integer srNo;
        private String category;              // Document / Instrument / Gauge
        private String itemName;
        private boolean additionalItem;
        private boolean usedForProcess = true;
        private boolean usedForFinal = true;
        private String makeModel;
        private String capacityRange;
        private String serialNumber;
        private String certifyingLabName;
        private String calibrationCertificateNo;
        private LocalDate calibrationDate;
        private LocalDate calibrationDueDate;
        private String masterEquipDetails;
        private String masterEquipNablDetails;
        private Integer notificationDays;
        private String itemCertificateFilePath; // optional PDF: blob name from POST /upload
        private String itemCertificateFileName;
    }

    /** Result of an upload: blob name to send back in the register, and the original file name. */
    public record UploadedFileDto(String path, String fileName) {}

    /** A stored file streamed back to the browser. */
    public record FileContentDto(byte[] bytes, String contentType, String fileName) {}
}
