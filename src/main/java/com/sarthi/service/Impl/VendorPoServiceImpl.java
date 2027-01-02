package com.sarthi.service.Impl;

import com.sarthi.dto.vendorDtos.VendorPoHeaderResponseDto;
import com.sarthi.dto.vendorDtos.VendorPoItemsResponseDto;
import com.sarthi.entity.PoHeader;
import com.sarthi.entity.PoItem;
import com.sarthi.repository.PoHeaderRepository;
import com.sarthi.service.VendorPoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class VendorPoServiceImpl implements VendorPoService {

    private static final Logger logger = LoggerFactory.getLogger(VendorPoServiceImpl.class);
    private static final String RAIL_IC_ISSUED_STATUS = "SEND_CALL_TO_IBS";

    @Autowired
    private PoHeaderRepository poHeaderRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.RailwayMasterRepository railwayMasterRepository;

    /** railway_master code -> short name (e.g. "06" -> "SR"), refreshed every 10 minutes. */
    private volatile java.util.Map<String, String> rlyShortNameByCode = java.util.Map.of();
    private volatile long rlyShortNameLoadedAt = 0L;

    /** Railway short name for the PO prefix: railway_master first, then the PO's own short name, else the code. */
    private String resolveRailwayShortName(String rlyCode, String poShortName) {
        if (rlyCode != null && !rlyCode.isEmpty()) {
            long now = System.currentTimeMillis();
            if (now - rlyShortNameLoadedAt > 600_000L) {
                try {
                    java.util.Map<String, String> m = new java.util.HashMap<>();
                    for (com.sarthi.Sleeper.dto.RlyProjection r : railwayMasterRepository.getUniqueRlyList()) {
                        if (r.getRlyCd() != null && r.getRlyShortName() != null && !r.getRlyShortName().trim().isEmpty()) {
                            String code = r.getRlyCd().trim();
                            m.put(code, r.getRlyShortName().trim());
                            m.put(code.replaceFirst("^0+(?=.)", ""), r.getRlyShortName().trim());
                        }
                    }
                    rlyShortNameByCode = m;
                    rlyShortNameLoadedAt = now;
                } catch (Exception ignored) {
                    // keep the last loaded map
                }
            }
            String name = rlyShortNameByCode.get(rlyCode);
            if (name == null) name = rlyShortNameByCode.get(rlyCode.replaceFirst("^0+(?=.)", ""));
            if (name != null) return name;
        }
        if (poShortName != null && !poShortName.trim().isEmpty()) return poShortName.trim();
        return rlyCode;
    }

    /** Rail Pad material diversion: Final qty diverted away from a PO serial. */
    @Autowired
    private com.sarthi.SRailPad.diversion.repository.RailDiversionRequestRepository railDiversionRequestRepository;

    @Autowired
    private com.sarthi.repository.PoMaDetailRepository poMaDetailRepository;

    @Autowired
    private com.sarthi.repository.PoItemRepository poItemRepository;

    @Autowired
    private com.sarthi.SRailPad.repository.inspectionCall.RailInspectionCallRepository railInspectionCallRepository;

    @Autowired
    private com.sarthi.SRailPad.repository.ieVerification.RailFinalInspectionLotResultsRepository railFinalInspectionLotResultsRepository;

    @Autowired
    private com.sarthi.Sleeper.repository.VendorPlantRepository vendorPlantRepository;

    @Autowired
    private com.sarthi.SRailPad.repository.RailVendorPlantsRepository railVendorPlantsRepository;


    @Override
    public List<VendorPoHeaderResponseDto> getPoListByVendorCode(String vendorCode, String vendorType) {
        return getPoListByVendorCode(vendorCode, vendorType, null);
    }

    @Override
    public List<VendorPoHeaderResponseDto> getPoListByVendorCode(String vendorCode, String vendorType, String plantId) {
        logger.info("[DB Debug] Entering getPoListByVendorCode for vendor: {}, type: {}, plantId: {}", vendorCode, vendorType, plantId);

        String type = null;
        boolean isSleeper = false;
        boolean isRailPad = false;
        if (vendorType != null && !vendorType.trim().isEmpty()) {
            String vt = vendorType.trim();
            if (vt.equalsIgnoreCase("ERC") || vt.equalsIgnoreCase("Elastic Rail Clips")) {
                type = "Elastic Rail Clips";
            } else if (vt.equalsIgnoreCase("Sleeper") || vt.equalsIgnoreCase("PSC Mainline Sleeper")) {
                type = "PSC Mainline Sleeper";
                isSleeper = true;
            } else if (vt.equalsIgnoreCase("Rail Pads") || vt.equalsIgnoreCase("RailPad")
                    || vt.equalsIgnoreCase("Rail Pad") || vt.equalsIgnoreCase("RailPads")) {
                type = "Rail Pads";
                isRailPad = true;
            } else {
                type = vt;
            }
        }

        List<PoHeader> poHeaders = List.of();
        if (vendorCode != null && !vendorCode.trim().isEmpty()) {
            if (type != null && !type.trim().isEmpty()) {
                poHeaders = poHeaderRepository.findAllByVendorCodeAndItemCatDescrWithItems(vendorCode, type);
                if (poHeaders.isEmpty()) {
                    String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                    poHeaders = poHeaderRepository.findAllByVendorCodeAndItemCatDescrWithItems(altCode, type);
                }
                // Sleeper vendors also hold PSC Special Sleepers POs (saved via PO sync), list them with Mainline POs
                if (isSleeper) {
                    List<PoHeader> special = poHeaderRepository.findAllByVendorCodeAndItemCatDescrWithItems(vendorCode, "PSC Special Sleepers");
                    if (special.isEmpty()) {
                        String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                        special = poHeaderRepository.findAllByVendorCodeAndItemCatDescrWithItems(altCode, "PSC Special Sleepers");
                    }
                    if (!special.isEmpty()) {
                        java.util.Map<Object, PoHeader> merged = new java.util.LinkedHashMap<>();
                        for (PoHeader p : poHeaders) merged.putIfAbsent(p.getId() != null ? p.getId() : p, p);
                        for (PoHeader p : special) merged.putIfAbsent(p.getId() != null ? p.getId() : p, p);
                        poHeaders = new java.util.ArrayList<>(merged.values());
                    }
                }
            } else {
                poHeaders = poHeaderRepository.findAllByVendorCodeWithItems(vendorCode);
                if (poHeaders.isEmpty()) {
                    String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                    poHeaders = poHeaderRepository.findAllByVendorCodeWithItems(altCode);
                }
            }
        }

        // Resolve RIO from the active plantId for Sleeper and RailPad POs (used for case number resolution)
        String resolvedRio = null;
        if (isSleeper && vendorPlantRepository != null) {
            try {
                if (plantId != null && !plantId.trim().isEmpty()) {
                    var plantOpt = vendorPlantRepository.findByPlantId(plantId.trim());
                    if (plantOpt.isPresent() && plantOpt.get().getRio() != null) {
                        resolvedRio = plantOpt.get().getRio();
                    } else {
                        var matching = vendorPlantRepository.findMatchingPlants(plantId.trim());
                        if (matching != null && !matching.isEmpty() && matching.get(0).getRio() != null) {
                            resolvedRio = matching.get(0).getRio();
                        }
                    }
                }
                // Fallback to vendor plants by vendorCode
                if (resolvedRio == null && vendorCode != null && !vendorCode.trim().isEmpty()) {
                    var plants = vendorPlantRepository.findByVendorCode(vendorCode.trim());
                    if (plants == null || plants.isEmpty()) {
                        String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                        plants = vendorPlantRepository.findByVendorCode(altCode);
                    }
                    if (plants != null && !plants.isEmpty()) {
                        for (var vp : plants) {
                            if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                resolvedRio = vp.getRio();
                                break;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("Error resolving plant RIO for Sleeper POs: {}", e.getMessage());
            }
            logger.info("[DB Debug] Resolved Sleeper RIO: {} for plantId: {}, vendorCode: {}", resolvedRio, plantId, vendorCode);
        } else if (isRailPad && railVendorPlantsRepository != null) {
            try {
                if (plantId != null && !plantId.trim().isEmpty()) {
                    var plantOpt = railVendorPlantsRepository.findByPlantId(plantId.trim());
                    if (plantOpt.isPresent() && plantOpt.get().getRio() != null) {
                        resolvedRio = plantOpt.get().getRio();
                    }
                }
                // Fallback to vendor plants by vendorCode
                if (resolvedRio == null && vendorCode != null && !vendorCode.trim().isEmpty()) {
                    var plants = railVendorPlantsRepository.findByVendorCode(vendorCode.trim());
                    if (plants == null || plants.isEmpty()) {
                        String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                        plants = railVendorPlantsRepository.findByVendorCode(altCode);
                    }
                    if (plants != null && !plants.isEmpty()) {
                        for (var vp : plants) {
                            if (vp.getRio() != null && !vp.getRio().trim().isEmpty()) {
                                resolvedRio = vp.getRio();
                                break;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("Error resolving plant RIO for RailPad POs: {}", e.getMessage());
            }
            logger.info("[DB Debug] Resolved RailPad RIO: {} for plantId: {}, vendorCode: {}", resolvedRio, plantId, vendorCode);
        }

        // Fetch all inspection calls for this vendor (combining both with & without colon variants)
        List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> vendorCalls = new java.util.ArrayList<>();
        try {
            if (railInspectionCallRepository != null && vendorCode != null && !vendorCode.trim().isEmpty()) {
                List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> primaryCalls = railInspectionCallRepository.findAllByVendorCode(vendorCode);
                if (primaryCalls != null && !primaryCalls.isEmpty()) {
                    vendorCalls.addAll(primaryCalls);
                }
                String altCode = vendorCode.startsWith(":") ? vendorCode.substring(1) : ":" + vendorCode;
                List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> altCalls = railInspectionCallRepository.findAllByVendorCode(altCode);
                if (altCalls != null && !altCalls.isEmpty()) {
                    for (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall ac : altCalls) {
                        if (vendorCalls.stream().noneMatch(c -> c.getId() != null && c.getId().equals(ac.getId()))) {
                            vendorCalls.add(ac);
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Error fetching rail inspection calls for vendor {}: {}", vendorCode, e.getMessage());
            vendorCalls = List.of();
        }
        logger.info("[DB Debug] Found {} total inspection calls for vendor {}", vendorCalls.size(), vendorCode);

        // Fetch lot results for all RPF final calls in batch
        java.util.Map<String, List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults>> lotResultsByCallNo = new java.util.HashMap<>();
        try {
            List<String> rpfCallNos = vendorCalls.stream()
                    .map(com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall::getCallNo)
                    .filter(cn -> cn != null && cn.startsWith("RPF"))
                    .distinct()
                    .toList();
            if (railFinalInspectionLotResultsRepository != null && !rpfCallNos.isEmpty()) {
                List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> allLots = 
                        railFinalInspectionLotResultsRepository.findAllByCallNoIn(rpfCallNos);
                if (allLots != null && !allLots.isEmpty()) {
                    lotResultsByCallNo = allLots.stream()
                            .filter(l -> l.getCallNo() != null)
                            .collect(java.util.stream.Collectors.groupingBy(com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults::getCallNo));
                }
            }
        } catch (Exception e) {
            logger.warn("Error fetching rail final inspection lot results for vendor {}: {}", vendorCode, e.getMessage());
        }

        final List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> finalVendorCalls = vendorCalls;
        final java.util.Map<String, List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults>> finalLotResultsByCallNo = lotResultsByCallNo;
        final String finalResolvedRio = resolvedRio;
        return poHeaders.stream()
                .map(po -> mapToHeaderDto(po, finalVendorCalls, finalLotResultsByCallNo, finalResolvedRio))
                .toList();
    }

    public String getPdfPathByRawPoNo(String rawPoNo) {
        if (rawPoNo == null || rawPoNo.trim().isEmpty())
            return null;
        String clean = rawPoNo.trim();
        return poHeaderRepository.findFirstByPoNoOrL5PoNo(clean)
                .or(() -> poHeaderRepository.findByPoNo(clean))
                .or(() -> {
                    String[] parts = clean.split("/");
                    for (String part : parts) {
                        String p = part.trim();
                        if (!p.isEmpty()) {
                            Optional<com.sarthi.entity.PoHeader> found = poHeaderRepository.findFirstByPoNoOrL5PoNo(p);
                            if (found.isPresent()) return found;
                        }
                    }
                    return Optional.empty();
                })
                .or(() -> {
                    // Try stripping railway prefix if clean contains a hyphen (e.g. "NCR-63245440202594" or "NCR-63245440202594/002")
                    if (clean.contains("-")) {
                        String withoutPrefix = clean.substring(clean.indexOf('-') + 1).trim();
                        if (!withoutPrefix.isEmpty()) {
                            Optional<com.sarthi.entity.PoHeader> found = poHeaderRepository.findFirstByPoNoOrL5PoNo(withoutPrefix);
                            if (found.isPresent()) return found;
                            if (withoutPrefix.contains("/")) {
                                for (String p : withoutPrefix.split("/")) {
                                    String pt = p.trim();
                                    if (!pt.isEmpty()) {
                                        Optional<com.sarthi.entity.PoHeader> f = poHeaderRepository.findFirstByPoNoOrL5PoNo(pt);
                                        if (f.isPresent()) return f;
                                    }
                                }
                            }
                        }
                    }
                    return Optional.empty();
                })
                .map(com.sarthi.entity.PoHeader::getPdfPath)
                .orElse(null);
    }

    /**
     * Resolves single Case No for Sleeper POs based on the plant's RIO.
     * If the PO's caseNo contains multiple comma-separated case numbers, picks the one starting
     * with the same first character as the plant's RIO (e.g. RIO="NIRIO" -> picks case starting with 'N').
     */
    public String resolveSleeperCaseNo(String rawCaseNo, String rio) {
        if (rawCaseNo == null || rawCaseNo.trim().isEmpty()) {
            return null;
        }
        String trimmedCaseNo = rawCaseNo.trim();
        String[] parts = trimmedCaseNo.split(",");

        if (rio != null && !rio.trim().isEmpty()) {
            String cleanRio = rio.trim().toUpperCase();
            String firstLetter = cleanRio.substring(0, 1);
            for (String part : parts) {
                String p = part.trim();
                if (p.toUpperCase().startsWith(firstLetter)) {
                    return p;
                }
            }
            // No part matches this RIO — show N/A
            return "N/A";
        }

        // No RIO provided — return first non-empty part
        for (String part : parts) {
            String p = part.trim();
            if (!p.isEmpty()) {
                return p;
            }
        }
        return parts[0].trim();
    }

    private VendorPoHeaderResponseDto mapToHeaderDto(PoHeader poHeader,
            List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> vendorCalls,
            java.util.Map<String, List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults>> lotResultsByCallNo,
            String resolvedRio) {

        VendorPoHeaderResponseDto dto = new VendorPoHeaderResponseDto();

        dto.setPoNo(poHeader.getPoNo());
        dto.setPoDate(
                poHeader.getPoDate() != null
                        ? poHeader.getPoDate()
                                .atZone(java.time.ZoneId.systemDefault())      // treat as IST (JVM timezone)
                                .withZoneSameInstant(java.time.ZoneOffset.UTC) // convert back to UTC
                                .toLocalDate()
                                .toString()                                     // e.g. "2025-10-15"
                        : null);
        dto.setPoDes(poHeader.getFirmDetails());
        dto.setUnit(poHeader.getItems() != null && !poHeader.getItems().isEmpty()
                && poHeader.getItems().get(0).getUom() != null
                        ? poHeader.getItems().get(0).getUom()
                        : "Nos");
        dto.setRlyShortName(poHeader.getRlyShortName());
        dto.setRlyCd(poHeader.getRlyCd());
        dto.setItemCategory(poHeader.getItemCatDescr());
        dto.setStatus(poHeader.getPoStatus());
        dto.setPdfPath(poHeader.getPdfPath());

        // Case No resolution: for Sleeper and RailPad, pick the comma-separated part matching the plant's RIO
        if (resolvedRio != null) {
            dto.setCaseNo(resolveSleeperCaseNo(poHeader.getCaseNo(), resolvedRio));
        } else {
            dto.setCaseNo(poHeader.getCaseNo());
        }

        dto.setPoKey(poHeader.getPoKey());
        String rlyCode = poHeader.getRlyCd() == null ? "" : poHeader.getRlyCd().trim();
        String railwayPrefix = resolveRailwayShortName(rlyCode, poHeader.getRlyShortName());
        String rawPoNo = poHeader.getPoNo();
        if (railwayPrefix != null && !railwayPrefix.trim().isEmpty()
                && rawPoNo != null && !rawPoNo.trim().isEmpty()) {
            String prefix = railwayPrefix.trim();
            String poNumber = rawPoNo.trim();
            // PO numbers stored with the railway code prefix (e.g. "06-123") show the short name instead
            if (!rlyCode.isEmpty() && !rlyCode.equalsIgnoreCase(prefix)
                    && poNumber.toUpperCase().startsWith(rlyCode.toUpperCase() + "-")) {
                poNumber = poNumber.substring(rlyCode.length() + 1);
            }
            String upperPoNumber = poNumber.toUpperCase();
            dto.setPoNoWithPrefix(upperPoNumber.startsWith(prefix.toUpperCase() + "-")
                    ? poNumber
                    : prefix + "-" + poNumber);
        } else {
            dto.setPoNoWithPrefix(rawPoNo);
        }

        BigDecimal totalQty = poHeader.getItems().stream()
                .map(this::exactQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setQty(totalQty);

        BigDecimal totalVal = poHeader.getItems().stream()
                .map(item -> item.getValue() != null ? item.getValue() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setTotalValue(totalVal);

        List<VendorPoItemsResponseDto> itemDtos = poHeader.getItems()
                .stream()
                .filter(item -> !(item.getItemSrNo() == null && item.getItemDesc() == null && (item.getQty() == null || item.getQty() == 0)))
                .map(item -> mapToItemDto(item, vendorCalls, lotResultsByCallNo))
                .toList();

        dto.setPoItem(itemDtos);
        dto.setFinalQtyAcceptedTillNow(itemDtos.stream()
                .map(item -> item.getAcceptedTillNow() != null ? item.getAcceptedTillNow() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        dto.setQuantityRemaining(itemDtos.stream()
                .map(item -> item.getDue() != null ? item.getDue() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        return dto;
    }

    /** Exact PO item qty incl. decimals (e.g. 4524.36 Mtr); falls back to the integer qty. */
    private BigDecimal exactQty(PoItem item) {
        if (item.getQtyExact() != null) return item.getQtyExact().stripTrailingZeros();
        return BigDecimal.valueOf(item.getQty() != null ? item.getQty() : 0);
    }

    private VendorPoItemsResponseDto mapToItemDto(PoItem item,
            List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> vendorCalls,
            java.util.Map<String, List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults>> lotResultsByCallNo) {

        VendorPoItemsResponseDto dto = new VendorPoItemsResponseDto();

        String basePoNo = item.getPoHeader() != null ? item.getPoHeader().getPoNo() : "";
        String srNo = item.getItemSrNo();
        String poSrNo = (srNo != null && !srNo.trim().isEmpty() && !srNo.equalsIgnoreCase("null"))
                ? basePoNo + "/" + srNo.trim()
                : basePoNo;

        dto.setPoSerialNo(poSrNo);
        dto.setPoDes(item.getItemDesc());
        dto.setConigness(item.getImmsConsigneeName());
        BigDecimal itemQtyExact = exactQty(item);
        dto.setOrderedQty(itemQtyExact);
        dto.setItemSrNo(srNo);

        String itemUom = item.getUom();
        if (itemUom == null || itemUom.trim().isEmpty()) {
            if (item.getPoHeader() != null && item.getPoHeader().getItems() != null
                    && !item.getPoHeader().getItems().isEmpty()) {
                itemUom = item.getPoHeader().getItems().get(0).getUom();
            }
        }
        if (itemUom == null || itemUom.trim().isEmpty()) {
            itemUom = "Nos.";
        }
        dto.setUom(itemUom);
        dto.setUnit(itemUom);

        // Filter all active RPF calls matching this PO and Sr No
        final boolean isSetUom = itemUom != null && itemUom.toUpperCase().contains("SET");

        List<com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall> matchingCalls = vendorCalls.stream()
                .filter(c -> {
                    String cPoNo = c.getPoNo();
                    String callNo = c.getCallNo();

                    if (cPoNo == null || callNo == null || !callNo.startsWith("RPF"))
                        return false;

                    // Exclude WITHDRAWN or CANCELLED calls
                    String status = c.getStatus() != null ? c.getStatus().toUpperCase() : "";
                    if (status.contains("WITHDRAW") || status.contains("CANCEL"))
                        return false;

                    // Verify Base PO number
                    String cBasePo = cPoNo.contains("/") ? cPoNo.split("/")[0].trim() : cPoNo.trim();
                    if (!cBasePo.equalsIgnoreCase(basePoNo.trim()))
                        return false;

                    // Match SR Number (supporting both c.poSr and c.poNo with slash)
                    String cPoSr = c.getPoSr();
                    if (cPoSr != null && !cPoSr.trim().isEmpty()) {
                        return isPoSrMatch(cPoSr, srNo);
                    } else if (cPoNo.contains("/")) {
                        String storedSr = cPoNo.substring(cPoNo.indexOf("/") + 1).trim();
                        return isPoSrMatch(storedSr, srNo);
                    }

                    return false;
                })
                .toList();

        int totalOffered = matchingCalls.stream()
                .mapToInt(c -> {
                    if (isSetUom && c.getNoOfSets() != null && c.getNoOfSets() > 0) {
                        return c.getNoOfSets();
                    }
                    return c.getTotalQty() != null ? c.getTotalQty() : 0;
                })
                .sum();

        // Calculate accepted qty from rail_final_inspection_lot_results for matching calls
        // Accepted counts only once the IC is issued (SEND_CALL_TO_IBS); open calls hold their full offered qty
        int totalAccepted = 0;
        int openOffered = 0;
        if (lotResultsByCallNo != null) {
            for (com.sarthi.SRailPad.entity.inspectionCall.RailInspectionCall c : matchingCalls) {
                if (!"DIVERTED_PASSED".equalsIgnoreCase(c.getCallCategory())
                        && !RAIL_IC_ISSUED_STATUS.equalsIgnoreCase(c.getStatus())) {
                    openOffered += (isSetUom && c.getNoOfSets() != null && c.getNoOfSets() > 0)
                            ? c.getNoOfSets() : (c.getTotalQty() != null ? c.getTotalQty() : 0);
                    continue;
                }
                List<com.sarthi.SRailPad.entity.ieVerification.RailFinalInspectionLotResults> lots =
                        lotResultsByCallNo.getOrDefault(c.getCallNo(), List.of());
                if (lots == null || lots.isEmpty()) {
                    // Material diversion: a diverted-passed Final call has no lot results; its diverted qty is accepted
                    if ("DIVERTED_PASSED".equalsIgnoreCase(c.getCallCategory())) {
                        totalAccepted += (isSetUom && c.getNoOfSets() != null && c.getNoOfSets() > 0)
                                ? c.getNoOfSets() : (c.getTotalQty() != null ? c.getTotalQty() : 0);
                    }
                    continue;
                }

                boolean isNcr = (c.getRailPadType() != null && (c.getRailPadType().toUpperCase().contains("NCR") || c.getRailPadType().toUpperCase().contains("NYLON")))
                        || lots.stream().anyMatch(l -> l.getRailpadType() != null && (l.getRailpadType().toUpperCase().contains("NCR") || l.getRailpadType().toUpperCase().contains("NYLON")));

                if (isNcr) {
                    // For NCRGRSP: same accepted qty is stored for all lots of that call, so take single lot (max) accepted qty
                    int callAccepted = lots.stream()
                            .mapToInt(l -> l.getAcceptedQty() != null ? l.getAcceptedQty() : 0)
                            .max().orElse(0);
                    totalAccepted += callAccepted;
                } else {
                    // For CGRSP / GRSP / standard Railpad: sum across all lots of this call
                    int callAccepted = lots.stream()
                            .mapToInt(l -> l.getAcceptedQty() != null ? l.getAcceptedQty() : 0)
                            .sum();
                    totalAccepted += callAccepted;
                }
            }
        }

        // Material diversion: Final material approved for diversion away from this PO serial is no longer accepted here
        try {
            java.math.BigDecimal divertedAway = railDiversionRequestRepository.sumApprovedFinalDivertedFromSource(basePoNo.trim(), srNo);
            if (divertedAway != null && divertedAway.signum() > 0) {
                totalAccepted = Math.max(0, totalAccepted - divertedAway.setScale(0, java.math.RoundingMode.HALF_UP).intValue());
            }
        } catch (Exception ex) {
            logger.warn("[PO Stats] diversion adjustment skipped for {}: {}", poSrNo, ex.getMessage());
        }

        BigDecimal offeredQty = BigDecimal.valueOf(totalOffered);
        BigDecimal acceptedQty = BigDecimal.valueOf(totalAccepted);
        logger.info("[PO Stats] PO/SR: {}, Offered: {}, Accepted: {}", poSrNo, offeredQty, acceptedQty);

        dto.setOfferedTillNow(offeredQty);
        dto.setAcceptedTillNow(acceptedQty);
        BigDecimal dueVal = itemQtyExact.subtract(BigDecimal.valueOf((long) totalAccepted + openOffered));
        dto.setDue(dueVal.signum() < 0 ? BigDecimal.ZERO : dueVal);

        LocalDate effectiveOdp = resolveEffectiveOriginalDeliveryDate(item);
        LocalDate effectiveEdp = resolveEffectiveExtendedDeliveryDate(item);

        dto.setDeliveryPeriod(effectiveOdp != null ? effectiveOdp.toString() : null);
        dto.setDeliveryDate(effectiveOdp != null ? effectiveOdp.toString() : null);

        dto.setExtendedDeliveryPeriod(effectiveEdp != null ? effectiveEdp.toString() : null);
        dto.setExtendedDeliveryDate(effectiveEdp != null ? effectiveEdp.toString() : null);

        return dto;
    }

    private LocalDate getUtcDate(LocalDateTime dt) {
        if (dt == null) return null;
        return dt.atZone(java.time.ZoneId.systemDefault())
                 .withZoneSameInstant(java.time.ZoneOffset.UTC)
                 .toLocalDate();
    }

    private LocalDate resolveEffectiveOriginalDeliveryDate(PoItem item) {
        LocalDate currentOdp = getUtcDate(item.getDeliveryDate());
        if (currentOdp != null) {
            return currentOdp;
        }

        String poNo = item.getPoHeader() != null ? item.getPoHeader().getPoNo() : null;
        String poKey = item.getPoHeader() != null ? item.getPoHeader().getPoKey() : null;

        List<com.sarthi.entity.CricsPos.PoMaDetail> maDetails = List.of();
        if (poNo != null && !poNo.isBlank()) {
            maDetails = poMaDetailRepository.findByMaPoHeaderPoNo(poNo);
        }
        if ((maDetails == null || maDetails.isEmpty()) && poKey != null && !poKey.isBlank()) {
            maDetails = poMaDetailRepository.findByMaPoHeaderPoKey(poKey);
        }

        if (maDetails != null && !maDetails.isEmpty()) {
            String srNo = item.getItemSrNo();
            for (com.sarthi.entity.CricsPos.PoMaDetail d : maDetails) {
                // PO_SR only: MA_SR_NO is the MA row number, not a PO serial. "***" / blank = all serials.
                String poSr = d.getPoSr();
                String effectiveSr = isValidSrNo(poSr) ? poSr.trim() : null;

                boolean matches = false;
                if (effectiveSr != null) {
                    matches = isPoSrMatch(effectiveSr, srNo);
                } else {
                    matches = true; // Wildcard applies to all items
                }

                if (matches) {
                    LocalDate parsedDate = null;
                    if (d.getOrigDp() != null && !d.getOrigDp().isBlank()) {
                        parsedDate = parseDateFromMaValue(d.getOrigDp());
                    }
                    if (parsedDate == null && d.getOldValue() != null && !d.getOldValue().isBlank() && isDpField(d.getMaFld(), d.getMaFldDescr())) {
                        parsedDate = parseDateFromMaValue(d.getOldValue());
                    }
                    if (parsedDate != null) {
                        try {
                            item.setDeliveryDate(parsedDate.atTime(23, 59, 0));
                            poItemRepository.save(item);
                            logger.info("[MA ODP Update] Updated item {}/{} ODP to {} from po_ma_detail", poNo, srNo, parsedDate);
                        } catch (Exception e) {
                            logger.warn("Could not persist updated ODP for item {}: {}", srNo, e.getMessage());
                        }
                        return parsedDate;
                    }
                }
            }
        }
        return null;
    }

    private LocalDate resolveEffectiveExtendedDeliveryDate(PoItem item) {
        LocalDate currentEdp = getUtcDate(item.getExtendedDeliveryDate());
        LocalDate now = LocalDate.now();

        boolean isNullOrExpired = (currentEdp == null) || currentEdp.isBefore(now);

        if (isNullOrExpired) {
            String poNo = item.getPoHeader() != null ? item.getPoHeader().getPoNo() : null;
            String poKey = item.getPoHeader() != null ? item.getPoHeader().getPoKey() : null;

            List<com.sarthi.entity.CricsPos.PoMaDetail> maDetails = List.of();
            if (poNo != null && !poNo.isBlank()) {
                maDetails = poMaDetailRepository.findByMaPoHeaderPoNo(poNo);
            }
            if ((maDetails == null || maDetails.isEmpty()) && poKey != null && !poKey.isBlank()) {
                maDetails = poMaDetailRepository.findByMaPoHeaderPoKey(poKey);
            }

            if (maDetails != null && !maDetails.isEmpty()) {
                String srNo = item.getItemSrNo();
                LocalDate latestMaEdpDate = null;

                for (com.sarthi.entity.CricsPos.PoMaDetail d : maDetails) {
                    if (isDpField(d.getMaFld(), d.getMaFldDescr())) {
                        // PO_SR only: MA_SR_NO is the MA row number, not a PO serial. "***" / blank = all serials.
                        String poSr = d.getPoSr();
                        String effectiveSr = isValidSrNo(poSr) ? poSr.trim() : null;

                        boolean matches = false;
                        if (effectiveSr != null) {
                            matches = isPoSrMatch(effectiveSr, srNo);
                        } else {
                            matches = true; // Wildcard applies to all items
                        }

                        if (matches) {
                            LocalDate parsedDate = parseDateFromMaValue(d.getNewValue());
                            if (parsedDate != null) {
                                if (latestMaEdpDate == null || parsedDate.isAfter(latestMaEdpDate)) {
                                    latestMaEdpDate = parsedDate;
                                }
                            }
                        }
                    }
                }

                if (latestMaEdpDate != null) {
                    try {
                        item.setExtendedDeliveryDate(latestMaEdpDate.atTime(23, 59, 0));
                        poItemRepository.save(item);
                        logger.info("[MA EDP Update] Updated item {}/{} EDP to {} from po_ma_detail", poNo, srNo, latestMaEdpDate);
                    } catch (Exception e) {
                        logger.warn("Could not persist updated EDP for item {}: {}", srNo, e.getMessage());
                    }
                    return latestMaEdpDate;
                }
            }
        }
        return currentEdp;
    }

    private boolean isDpField(String maFld, String maFldDescr) {
        // DPST = "Delivery Period Start" – the start of the DP window, never the delivery (end) date
        if ((maFld != null && maFld.trim().equalsIgnoreCase("DPST"))
                || (maFldDescr != null && maFldDescr.toLowerCase().contains("start"))) {
            return false;
        }
        if (maFld != null && (maFld.equalsIgnoreCase("DP") || maFld.equalsIgnoreCase("DELV_DT") || maFld.equalsIgnoreCase("EXT_DELV_DT"))) {
            return true;
        }
        if (maFldDescr != null) {
            String descrLower = maFldDescr.toLowerCase();
            return descrLower.contains("delivery period") || descrLower.contains("delivery date") || descrLower.contains("dp");
        }
        return false;
    }

    private boolean isPoSrMatch(String maPoSr, String itemSrNo) {
        if (maPoSr == null || itemSrNo == null) return false;
        String cleanMa = maPoSr.trim();
        String cleanItem = itemSrNo.trim();
        if (cleanMa.equalsIgnoreCase(cleanItem)) return true;
        if (cleanMa.equals("***") || cleanMa.equalsIgnoreCase("ALL")) return true;
        try {
            return Integer.parseInt(cleanMa) == Integer.parseInt(cleanItem);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isValidSrNo(String val) {
        if (val == null || val.isBlank()) return false;
        String clean = val.trim();
        if (clean.equals("***") || clean.contains("*") || clean.equalsIgnoreCase("null") || clean.equals("000")) {
            return false;
        }
        try {
            Integer.parseInt(clean);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static LocalDate parseDateFromMaValue(String rawValue) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return null;
        }
        String val = rawValue.trim();

        if (val.contains("(")) {
            val = val.substring(0, val.indexOf("(")).trim();
        }

        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                "(\\d{1,2}[-/][A-Za-z]{3}[-/]\\d{2,4}|\\d{1,2}[-/]\\d{1,2}[-/]\\d{2,4}|\\d{4}[-/]\\d{1,2}[-/]\\d{1,2})")
                .matcher(val);
        if (m.find()) {
            val = m.group(1);
        }

        List<java.time.format.DateTimeFormatter> formatters = List.of(
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yy").toFormatter(java.util.Locale.ENGLISH),
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yyyy").toFormatter(java.util.Locale.ENGLISH),
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d-MMM-yy").toFormatter(java.util.Locale.ENGLISH),
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d-MMM-yyyy").toFormatter(java.util.Locale.ENGLISH),
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"),
                java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"),
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"),
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yy"),
                java.time.format.DateTimeFormatter.ofPattern("dd-MM-yy"),
                // single-digit day / month (e.g. 1/3/2027, 5-1-27) and month names with "/" (e.g. 15/Jan/2027)
                java.time.format.DateTimeFormatter.ofPattern("d/M/yyyy"),
                java.time.format.DateTimeFormatter.ofPattern("d-M-yyyy"),
                java.time.format.DateTimeFormatter.ofPattern("d/M/yy"),
                java.time.format.DateTimeFormatter.ofPattern("d-M-yy"),
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d/MMM/yyyy").toFormatter(java.util.Locale.ENGLISH),
                new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d/MMM/yy").toFormatter(java.util.Locale.ENGLISH)
        );

        for (java.time.format.DateTimeFormatter fmt : formatters) {
            try {
                return LocalDate.parse(val, fmt);
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
