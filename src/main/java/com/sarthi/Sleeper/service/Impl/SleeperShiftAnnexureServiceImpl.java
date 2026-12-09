package com.sarthi.Sleeper.service.Impl;

import com.sarthi.Sleeper.dto.ShiftAnnexureDtos.SleeperShiftAnnexureSheetDto;
import com.sarthi.Sleeper.service.BatchWeighmentService;
import com.sarthi.Sleeper.service.CompactionService;
import com.sarthi.Sleeper.service.DemouldingInspectionService;
import com.sarthi.Sleeper.service.HtsWirePlacementService;
import com.sarthi.Sleeper.service.MoistureAnalysisEntryService;
import com.sarthi.Sleeper.service.MouldPreparationService;
import com.sarthi.Sleeper.service.SleeperShiftAnnexureService;
import com.sarthi.Sleeper.service.SteamCubeService;
import com.sarthi.Sleeper.service.SteamCubeTestingService;
import com.sarthi.Sleeper.service.SteamCuringService;
import com.sarthi.Sleeper.service.wireTensioningService;
import com.sarthi.Sleeper.util.SleeperShiftKey;
import com.sarthi.Sleeper.util.SleeperShiftWindow;
import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Process annexure sheets: one per shift date and shift, holding every IE's records of the plant per stage.
 * <p>
 * Not {@code @Transactional} on purpose: the stage services attach child rows through setters on
 * orphanRemoval collections, as the duty screens do, and a read-write transaction would flush those
 * replaced collections at commit and fail.
 */
@Slf4j
@Service
public class SleeperShiftAnnexureServiceImpl implements SleeperShiftAnnexureService {

    // Same dd/MM/yyyy format as the duty-screen APIs; STRICT rejects impossible dates such as 31/02/2026
    private static final DateTimeFormatter API_DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final BatchWeighmentService batchWeighmentService;
    private final MouldPreparationService mouldPreparationService;
    private final HtsWirePlacementService htsWirePlacementService;
    private final wireTensioningService wiretensioningService;
    private final CompactionService compactionService;
    private final SteamCuringService steamCuringService;
    private final SteamCubeService steamCubeService;
    private final SteamCubeTestingService steamCubeTestingService;
    private final DemouldingInspectionService demouldingInspectionService;
    private final MoistureAnalysisEntryService moistureAnalysisEntryService;
    private final int maxRangeDays;

    public SleeperShiftAnnexureServiceImpl(
            BatchWeighmentService batchWeighmentService,
            MouldPreparationService mouldPreparationService,
            HtsWirePlacementService htsWirePlacementService,
            wireTensioningService wiretensioningService,
            CompactionService compactionService,
            SteamCuringService steamCuringService,
            SteamCubeService steamCubeService,
            SteamCubeTestingService steamCubeTestingService,
            DemouldingInspectionService demouldingInspectionService,
            MoistureAnalysisEntryService moistureAnalysisEntryService,
            @Value("${sleeper.shift-annexure.max-range-days:31}") int maxRangeDays) {
        this.batchWeighmentService = batchWeighmentService;
        this.mouldPreparationService = mouldPreparationService;
        this.htsWirePlacementService = htsWirePlacementService;
        this.wiretensioningService = wiretensioningService;
        this.compactionService = compactionService;
        this.steamCuringService = steamCuringService;
        this.steamCubeService = steamCubeService;
        this.steamCubeTestingService = steamCubeTestingService;
        this.demouldingInspectionService = demouldingInspectionService;
        this.moistureAnalysisEntryService = moistureAnalysisEntryService;
        this.maxRangeDays = maxRangeDays;
    }

    @Override
    public List<SleeperShiftAnnexureSheetDto> getSheets(
            String plantId,
            String vendorCode,
            String fromDate,
            String toDate,
            String shifts) {

        String plant = requireText(plantId, "Plant is required.");
        String vendor = requireText(vendorCode, "Vendor code is required.");
        LocalDate from = parseDate(fromDate, "From date");
        LocalDate to = parseDate(toDate, "To date");
        validateRange(from, to);
        List<String> shiftCodes = parseShifts(shifts);

        List<SleeperShiftAnnexureSheetDto> sheets = buildSheets(plant, vendor, shiftCodes, from, to);
        log.info("Process annexure sheets: plant={}, vendor={}, from={}, to={}, shifts={}, sheets={}",
                plant, vendor, from, to, shiftCodes, sheets.size());
        return sheets;
    }

    // One bulk query per stage; each stage service splits its rows into shifts with the duty screens' windows
    private List<SleeperShiftAnnexureSheetDto> buildSheets(
            String plant, String vendor, List<String> shifts, LocalDate from, LocalDate to) {

        SortedMap<SleeperShiftKey, SleeperShiftAnnexureSheetDto> sheets =
                new TreeMap<>(SleeperShiftWindow.keyOrder(shifts));
        addStage(sheets, batchWeighmentService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setBatchWeighment);
        addStage(sheets, mouldPreparationService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setMouldPreparation);
        addStage(sheets, htsWirePlacementService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setHtsWire);
        addStage(sheets, wiretensioningService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setWireTensioning);
        addStage(sheets, compactionService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setCompaction);
        addStage(sheets, steamCuringService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setSteamCuring);
        addStage(sheets, steamCubeService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setSteamCube);
        addStage(sheets, steamCubeTestingService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setSteamCubeTesting);
        addStage(sheets, demouldingInspectionService.getShiftAnnexureRecords(plant, vendor, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setDemoulding);
        // Moisture analysis entries carry no vendor code, so they are matched by plant only
        addStage(sheets, moistureAnalysisEntryService.getShiftAnnexureRecords(plant, shifts, from, to),
                SleeperShiftAnnexureSheetDto::setMoistureAnalysis);
        return new ArrayList<>(sheets.values());
    }

    // A shift gets a sheet as soon as any stage has records in it; the other stages keep empty lists
    private static <D> void addStage(
            Map<SleeperShiftKey, SleeperShiftAnnexureSheetDto> sheets,
            Map<SleeperShiftKey, List<D>> records,
            BiConsumer<SleeperShiftAnnexureSheetDto, List<D>> setter) {
        records.forEach((key, rows) ->
                setter.accept(sheets.computeIfAbsent(key, SleeperShiftAnnexureServiceImpl::newSheet), rows));
    }

    private static SleeperShiftAnnexureSheetDto newSheet(SleeperShiftKey key) {
        SleeperShiftAnnexureSheetDto sheet = new SleeperShiftAnnexureSheetDto();
        sheet.setShiftDate(key.shiftDate().format(API_DATE));
        sheet.setShift(key.shift());
        return sheet;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw invalid(message);
        }
        return value.trim();
    }

    private static LocalDate parseDate(String value, String label) {
        String text = requireText(value, label + " is required.");
        try {
            return LocalDate.parse(text, API_DATE);
        } catch (DateTimeParseException e) {
            throw invalid(label + " must be a valid date in dd/MM/yyyy format.");
        }
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw invalid("From date must not be after To date.");
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days > maxRangeDays) {
            throw invalid("Date range must not exceed " + maxRangeDays + " days.");
        }
    }

    // Keeps the requested order, which orders the sheets, and drops blanks and repeats (case-insensitive)
    private static List<String> parseShifts(String shifts) {
        String text = requireText(shifts, "At least one shift is required.");
        Map<String, String> unique = new LinkedHashMap<>();
        for (String part : text.split(",")) {
            String shift = part.trim();
            if (!shift.isEmpty()) {
                unique.putIfAbsent(shift.toUpperCase(Locale.ROOT), shift);
            }
        }
        if (unique.isEmpty()) {
            throw invalid("At least one shift is required.");
        }
        return List.copyOf(unique.values());
    }

    private static InvalidInputException invalid(String message) {
        return new InvalidInputException(new ErrorDetails(
                AppConstant.INVALID_INPUT,
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION,
                message));
    }
}
