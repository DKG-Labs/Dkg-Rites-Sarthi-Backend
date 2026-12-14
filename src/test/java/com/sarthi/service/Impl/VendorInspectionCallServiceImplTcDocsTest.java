package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.entity.InventoryEntry;
import com.sarthi.entity.finalmaterial.FinalInspectionDetails;
import com.sarthi.entity.finalmaterial.FinalInspectionLotDetails;
import com.sarthi.entity.finalmaterial.FinalProcessIcMapping;
import com.sarthi.entity.processmaterial.ProcessInspectionDetails;
import com.sarthi.entity.processmaterial.ProcessRmIcMapping;
import com.sarthi.entity.rawmaterial.InspectionCall;
import com.sarthi.entity.rawmaterial.RmHeatQuantity;
import com.sarthi.entity.rawmaterial.RmInspectionDetails;
import com.sarthi.exception.BusinessException;
import com.sarthi.repository.InspectionCompleteDetailsRepository;
import com.sarthi.repository.InventoryEntryRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalInspectionLotDetailsRepository;
import com.sarthi.repository.finalmaterial.FinalProcessIcMappingRepository;
import com.sarthi.repository.processmaterial.ProcessInspectionDetailsRepository;
import com.sarthi.repository.processmaterial.ProcessRmIcMappingRepository;
import com.sarthi.repository.rawmaterial.InspectionCallRepository;
import com.sarthi.repository.rawmaterial.RmHeatQuantityRepository;
import com.sarthi.repository.rawmaterial.RmInspectionDetailsRepository;
import com.sarthi.service.AzureBlobStorageService;
import com.sarthi.service.CaseLetterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for TC resolution and merging in {@link VendorInspectionCallServiceImpl}
 * using lightweight JDK dynamic proxies (zero Spring context or ByteBuddy agent needed).
 */
class VendorInspectionCallServiceImplTcDocsTest {

    private Map<String, InspectionCall> callsByIc;
    private Map<Long, InspectionCall> callsById;
    private Map<Long, RmInspectionDetails> rmByIcId;
    private Map<Integer, List<RmHeatQuantity>> hqByRmDetailId;
    private Map<Long, List<ProcessInspectionDetails>> procByIcId;
    private Map<Long, List<ProcessRmIcMapping>> procRmByIcId;
    private Map<Long, FinalInspectionDetails> finalByIcId;
    private Map<Long, List<FinalInspectionLotDetails>> lotByFinalDetailId;
    private Map<Long, List<FinalProcessIcMapping>> finalProcByIcId;
    private List<InventoryEntry> inventoryRows;
    private Map<String, byte[]> blobsByPath;
    private List<String> downloadedPaths;
    private List<List<byte[]>> mergeInputs;
    private byte[] mergeOutput;
    private RuntimeException mergeFailure;

    private VendorInspectionCallServiceImpl service;

    @BeforeEach
    void setup() {
        callsByIc = new HashMap<>();
        callsById = new HashMap<>();
        rmByIcId = new HashMap<>();
        hqByRmDetailId = new HashMap<>();
        procByIcId = new HashMap<>();
        procRmByIcId = new HashMap<>();
        finalByIcId = new HashMap<>();
        lotByFinalDetailId = new HashMap<>();
        finalProcByIcId = new HashMap<>();
        inventoryRows = new ArrayList<>();
        blobsByPath = new HashMap<>();
        downloadedPaths = new ArrayList<>();
        mergeInputs = new ArrayList<>();
        mergeOutput = "MERGED".getBytes(StandardCharsets.UTF_8);
        mergeFailure = null;

        InspectionCallRepository callRepo = proxy(InspectionCallRepository.class, (method, args) -> switch (method.getName()) {
            case "findByIcNumber" -> Optional.ofNullable(callsByIc.get(args[0]));
            case "findFirstById" -> Optional.ofNullable(callsById.get(args[0]));
            default -> defaultValue(method);
        });

        RmHeatQuantityRepository hqRepo = proxy(RmHeatQuantityRepository.class, (method, args) -> switch (method.getName()) {
            case "findByRmDetailId" -> hqByRmDetailId.getOrDefault(args[0], List.of());
            default -> defaultValue(method);
        });

        RmInspectionDetailsRepository rmRepo = proxy(RmInspectionDetailsRepository.class, (method, args) -> switch (method.getName()) {
            case "findByIcId" -> Optional.ofNullable(rmByIcId.get(args[0]));
            default -> defaultValue(method);
        });

        ProcessInspectionDetailsRepository procRepo = proxy(ProcessInspectionDetailsRepository.class, (method, args) -> switch (method.getName()) {
            case "findByIcId" -> procByIcId.getOrDefault(args[0], List.of());
            default -> defaultValue(method);
        });

        ProcessRmIcMappingRepository procRmRepo = proxy(ProcessRmIcMappingRepository.class, (method, args) -> switch (method.getName()) {
            case "findByProcessIcId" -> procRmByIcId.getOrDefault(args[0], List.of());
            default -> defaultValue(method);
        });

        FinalInspectionDetailsRepository finalRepo = proxy(FinalInspectionDetailsRepository.class, (method, args) -> switch (method.getName()) {
            case "findByIcId" -> Optional.ofNullable(finalByIcId.get(args[0]));
            default -> defaultValue(method);
        });

        FinalInspectionLotDetailsRepository lotRepo = proxy(FinalInspectionLotDetailsRepository.class, (method, args) -> switch (method.getName()) {
            case "findByFinalDetailId" -> lotByFinalDetailId.getOrDefault(args[0], List.of());
            default -> defaultValue(method);
        });

        FinalProcessIcMappingRepository finalProcRepo = proxy(FinalProcessIcMappingRepository.class, (method, args) -> switch (method.getName()) {
            case "findByFinalIcId" -> finalProcByIcId.getOrDefault(args[0], List.of());
            default -> defaultValue(method);
        });

        InventoryEntryRepository invRepo = proxy(InventoryEntryRepository.class, (method, args) -> switch (method.getName()) {
            case "findByHeatNumberInAndVendorCodeIn" -> filterInventory((List<?>) args[0], null, (List<?>) args[1]);
            case "findByTcNumberInAndVendorCodeIn" -> filterInventory(null, (List<?>) args[0], (List<?>) args[1]);
            case "findByHeatNumberIn" -> filterInventory((List<?>) args[0], null, null);
            case "findByTcNumberIn" -> filterInventory(null, (List<?>) args[0], null);
            default -> defaultValue(method);
        });

        InspectionCompleteDetailsRepository certRepo = proxy(InspectionCompleteDetailsRepository.class, (method, args) -> defaultValue(method));

        CaseLetterService caseLetterService = proxy(CaseLetterService.class, (method, args) -> {
            if ("mergePdfs".equals(method.getName())) {
                @SuppressWarnings("unchecked")
                List<byte[]> list = (List<byte[]>) args[0];
                mergeInputs.add(list);
                if (mergeFailure != null) throw mergeFailure;
                return mergeOutput;
            }
            return defaultValue(method);
        });

        AzureBlobStorageService blobService = new AzureBlobStorageService() {
            @Override
            public byte[] downloadFileByPath(String pathOrFileName) {
                downloadedPaths.add(pathOrFileName);
                return blobsByPath.get(pathOrFileName);
            }
        };

        service = new VendorInspectionCallServiceImpl();
        ReflectionTestUtils.setField(service, "inspectionCallRepository", callRepo);
        ReflectionTestUtils.setField(service, "rmHeatQuantityRepository", hqRepo);
        ReflectionTestUtils.setField(service, "finalInspectionLotDetailsRepository", lotRepo);
        ReflectionTestUtils.setField(service, "inventoryEntryRepository", invRepo);
        ReflectionTestUtils.setField(service, "azureBlobStorageService", blobService);
        ReflectionTestUtils.setField(service, "rmInspectionDetailsRepository", rmRepo);
        ReflectionTestUtils.setField(service, "finalInspectionDetailsRepository", finalRepo);
        ReflectionTestUtils.setField(service, "inspectionCompleteDetailsRepository", certRepo);
        ReflectionTestUtils.setField(service, "finalProcessIcMappingRepository", finalProcRepo);
        ReflectionTestUtils.setField(service, "processInspectionDetailsRepository", procRepo);
        ReflectionTestUtils.setField(service, "processRmIcMappingRepository", procRmRepo);
        ReflectionTestUtils.setField(service, "caseLetterService", caseLetterService);
    }

    @Test
    void finalCallResolvesThroughProcessToRmChainAndMergesViaCaseLetterService() {
        registerCall(300L, "EF-26120103", ":13062");
        registerCall(200L, "EP-26120050", ":13062");
        registerCall(100L, "ER-26120010", ":13062");

        FinalInspectionDetails fd = new FinalInspectionDetails();
        fd.setId(30L);
        fd.setProcessIcId(200L);
        fd.setProcessIcNumber("EP-26120050");
        finalByIcId.put(300L, fd);

        ProcessRmIcMapping prim = new ProcessRmIcMapping();
        prim.setRmIcId(100L);
        prim.setRmIcNumber("ER-26120010");
        procRmByIcId.put(200L, List.of(prim));

        RmInspectionDetails rm = new RmInspectionDetails();
        rm.setId(10L);
        rmByIcId.put(100L, rm);

        RmHeatQuantity hq1 = new RmHeatQuantity();
        hq1.setHeatNumber("20290");
        hq1.setTcNumber("SAIL/BJR/RM/26-27/359");
        RmHeatQuantity hq2 = new RmHeatQuantity();
        hq2.setHeatNumber("20291");
        hq2.setTcNumber("SAIL/BJR/RM/26-27/360");
        hqByRmDetailId.put(10, List.of(hq1, hq2));

        String url1 = "https://uat.blob.core.windows.net/sarthi-documents/tc_%3A13062_359.pdf";
        String url2 = "https://uat.blob.core.windows.net/sarthi-documents/tc_%3A13062_360.pdf";
        inventoryRows.add(makeInventory(":13062", "20290", "SAIL/BJR/RM/26-27/359", url1));
        inventoryRows.add(makeInventory(":13062", "20291", "SAIL/BJR/RM/26-27/360", url2));

        byte[] pdf1 = "PDF-1".getBytes(StandardCharsets.UTF_8);
        byte[] pdf2 = "PDF-2".getBytes(StandardCharsets.UTF_8);
        blobsByPath.put(url1, pdf1);
        blobsByPath.put(url2, pdf2);

        assertTrue(service.hasTcDocs("EF-26120103"));
        assertTrue(downloadedPaths.isEmpty());

        byte[] result = service.getTcDocsByCallNo("EF-26120103");
        assertArrayEquals(mergeOutput, result);
        assertEquals(List.of(url1, url2), downloadedPaths);
        assertEquals(1, mergeInputs.size());
        assertEquals(List.of(pdf1, pdf2), mergeInputs.get(0));
    }

    @Test
    void finalCallExtractsEmbeddedCallNoFromCertificateAndPrefersVendorScopedEntries() {
        registerCall(301L, "EF-26120104", ":13062");
        registerCall(101L, "ER-0925260011", ":13062");

        FinalInspectionDetails fd = new FinalInspectionDetails();
        fd.setId(31L);
        fd.setRmIcNumber("E/ER-0925260011/ADITYA");
        finalByIcId.put(301L, fd);

        RmInspectionDetails rm = new RmInspectionDetails();
        rm.setId(11L);
        rm.setHeatNumbers("H-99");
        rmByIcId.put(101L, rm);

        String expectedUrl = "https://prod.blob.core.windows.net/sarthi-documents/vendor13062_h99.pdf";
        String wrongVendorUrl = "https://prod.blob.core.windows.net/sarthi-documents/other_vendor_h99.pdf";
        inventoryRows.add(makeInventory(":13062", "H-99", "TC-1", expectedUrl));
        inventoryRows.add(makeInventory(":99999", "H-99", "TC-OTHER", wrongVendorUrl));

        byte[] pdfBytes = "SINGLE-PDF".getBytes(StandardCharsets.UTF_8);
        blobsByPath.put(expectedUrl, pdfBytes);
        blobsByPath.put(wrongVendorUrl, "OTHER".getBytes(StandardCharsets.UTF_8));

        byte[] result = service.getTcDocsByCallNo("EF-26120104");
        assertArrayEquals(pdfBytes, result);
        assertEquals(List.of(expectedUrl), downloadedPaths);
    }

    @Test
    void finalCallWithDirectLotHeatsAndDivertedSourceIcResolvesSafelyWithCycle() {
        InspectionCall efCall = registerCall(302L, "EF-26120105", "13062");
        efCall.setSourceIcNo("EP-26120099");
        registerCall(202L, "EP-26120099", "13062");

        FinalInspectionDetails fd = new FinalInspectionDetails();
        fd.setId(32L);
        fd.setProcessIcNumber("EF-26120105"); // Intentional cycle to verify cycle guard
        finalByIcId.put(302L, fd);

        FinalInspectionLotDetails lot1 = new FinalInspectionLotDetails();
        lot1.setHeatNumber("LOT-HEAT-1");
        lotByFinalDetailId.put(32L, List.of(lot1));

        ProcessInspectionDetails pid = new ProcessInspectionDetails();
        pid.setHeatNumber("PROC-HEAT-2");
        procByIcId.put(202L, List.of(pid));

        String urlLot = "https://uat.blob.core.windows.net/sarthi-documents/lot1.pdf";
        inventoryRows.add(makeInventory(":88888", "LOT-HEAT-1", "TC-DIV", urlLot));
        byte[] expected = "DIVERTED-PDF".getBytes(StandardCharsets.UTF_8);
        blobsByPath.put(urlLot, expected);

        assertArrayEquals(expected, service.getTcDocsByCallNo("EF-26120105"));
    }

    @Test
    void rmCallMatchesByTcNumberWhenHeatDiffersAndThrowsNotFoundWhenBlank() {
        assertThrows(BusinessException.class, () -> service.getTcDocsByCallNo("  "));

        registerCall(105L, "ER-26121009", ":13062");
        RmInspectionDetails rm = new RmInspectionDetails();
        rm.setId(15L);
        rm.setTcNumber("SAIL/BJR/RM/26-27/999");
        rmByIcId.put(105L, rm);

        String urlTc = "tc_:13062_999.pdf";
        inventoryRows.add(makeInventory(":13062", "ALT-HEAT", "SAIL/BJR/RM/26-27/999", urlTc));
        byte[] expected = "TC-BY-NUMBER".getBytes(StandardCharsets.UTF_8);
        blobsByPath.put(urlTc, expected);

        assertArrayEquals(expected, service.getTcDocsByCallNo("ER-26121009"));
    }

    @Test
    void throwsInternalErrorBusinessExceptionWhenMergeFails() {
        registerCall(106L, "ER-26121010", ":13062");
        RmInspectionDetails rm = new RmInspectionDetails();
        rm.setId(16L);
        rm.setHeatNumbers("H1,H2");
        rmByIcId.put(106L, rm);

        inventoryRows.add(makeInventory(":13062", "H1", "T1", "u1.pdf"));
        inventoryRows.add(makeInventory(":13062", "H2", "T2", "u2.pdf"));
        blobsByPath.put("u1.pdf", "A".getBytes(StandardCharsets.UTF_8));
        blobsByPath.put("u2.pdf", "B".getBytes(StandardCharsets.UTF_8));
        mergeFailure = new RuntimeException("corrupt pdf");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.getTcDocsByCallNo("ER-26121010"));
        assertEquals(AppConstant.INTERNAL_SERVER_ERROR, ex.getErrorDetails().getErrorCode());
    }

    private InspectionCall registerCall(Long id, String icNumber, String vendorId) {
        InspectionCall call = new InspectionCall();
        call.setId(id);
        call.setIcNumber(icNumber);
        call.setVendorId(vendorId);
        callsByIc.put(icNumber, call);
        callsById.put(id, call);
        return call;
    }

    private List<InventoryEntry> filterInventory(List<?> heats, List<?> tcs, List<?> vendorCodes) {
        List<InventoryEntry> out = new ArrayList<>();
        for (InventoryEntry ie : inventoryRows) {
            if (heats != null && !heats.contains(ie.getHeatNumber())) continue;
            if (tcs != null && !tcs.contains(ie.getTcNumber())) continue;
            if (vendorCodes != null && !vendorCodes.contains(ie.getVendorCode())) continue;
            out.add(ie);
        }
        return out;
    }

    private static InventoryEntry makeInventory(String vendorCode, String heatNumber, String tcNumber, String tcFilePath) {
        InventoryEntry ie = new InventoryEntry();
        ie.setVendorCode(vendorCode);
        ie.setHeatNumber(heatNumber);
        ie.setTcNumber(tcNumber);
        ie.setTcFilePath(tcFilePath);
        return ie;
    }

    @FunctionalInterface
    private interface RepoHandler {
        Object invoke(Method method, Object[] args) throws Throwable;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> iface, RepoHandler handler) {
        InvocationHandler ih = (p, method, args) -> handler.invoke(method, args == null ? new Object[0] : args);
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, ih);
    }

    private static Object defaultValue(Method method) {
        Class<?> rt = method.getReturnType();
        if (rt.equals(Optional.class)) return Optional.empty();
        if (rt.equals(List.class)) return List.of();
        if (rt.equals(boolean.class) || rt.equals(Boolean.class)) return false;
        if (rt.equals(int.class) || rt.equals(Integer.class)) return 0;
        if (rt.equals(long.class) || rt.equals(Long.class)) return 0L;
        return null;
    }
}
