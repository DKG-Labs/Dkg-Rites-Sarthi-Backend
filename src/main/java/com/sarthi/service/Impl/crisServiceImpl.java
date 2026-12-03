package com.sarthi.service.Impl;

import com.sarthi.dto.WorkflowDtos.userRequestDto;
import com.sarthi.dto.crisDtos.*;
import com.sarthi.entity.*;
import com.sarthi.entity.CricsPos.*;
import com.sarthi.repository.*;
import com.sarthi.service.UserService;
import com.sarthi.service.crisService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.List;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@lombok.extern.slf4j.Slf4j
@Service
public class crisServiceImpl implements crisService {

    @Autowired
    private CrisAuthServic authService;

    @Autowired
    private org.springframework.web.client.RestTemplate crisRestTemplate;

    @org.springframework.beans.factory.annotation.Value("${cris.base-url}")
    private String crisBaseUrl;

    @Autowired
    private PoHeaderRepository headerRepo;
    @Autowired
    private PoItemRepository itemRepo;
    @Autowired
    private VendorMasterRepository vendorMasterRepository;
    @Autowired
    private UserService userService;
    @Autowired
    private UserMasterRepository userMasterRepository;
    @Autowired
    private RoleMasterRepository roleMasterRepository;
    @Autowired
    private UserRoleMasterRepository userRoleMasterRepository;
    @Autowired
    private PoMaHeaderRepository poMaHeaderRepository;
    @Autowired
    private PoMaDetailRepository poMaDetailRepository;
    @Autowired
    private PoCancellationHeaderRepository poCancellationHeaderRepo;

    @Autowired
    private PoCancellationDetailRepository poCancellationDetailRepo;
    @Autowired
    private AmendmentPoHeaderRepository amendmentPoHeaderRepository;
    @Autowired
    private AmendmentPoItemRepository amendmentPoItemRepository;

    @Autowired
    private CrisSyncStatusRepository statusRepo;

    @Transactional
    public void savePoFromFrontend(PoRequestDto request) {

        PoHeaderDto hdr = request.getPoHdr();
        List<PoItemDto> items = request.getPoDtl();

        if (hdr == null) {
            hdr = new PoHeaderDto();
        }

        // If POKEY missing in header, extract from items
        if ((hdr.getPOKEY() == null || hdr.getPOKEY().isBlank()) && items != null && !items.isEmpty()) {
            PoItemDto first = items.get(0);
            hdr.setPOKEY(first.getPOKEY());
            if (hdr.getRLY_CD() == null) hdr.setRLY_CD(first.getRLY());
            if (hdr.getPO_NO() == null) hdr.setPO_NO(first.getPO_NO());
            if (hdr.getBILL_PAY_OFF() == null) hdr.setBILL_PAY_OFF(first.getBILL_PAY_OFF());
        }

        // Validation
        if (hdr.getPOKEY() == null || hdr.getPOKEY().isBlank()) {
            throw new RuntimeException("POKEY is mandatory");
        }

        String poKey = hdr.getPOKEY();
        String rly = hdr.getRLY_CD();

        // Vendor Code cleanup
        String vendorCode = hdr.getIMMS_VENDOR_CODE();
        if (vendorCode != null) {
            hdr.setIMMS_VENDOR_CODE(vendorCode);
        }

        // Vendor + User creation
        try {
            createVendorIfNotExists(hdr);
        } catch (Exception e) {
            log.warn("Could not auto-create vendor user: {}", e.getMessage());
        }

        final String poNoLookup = hdr.getPO_NO();
        try {
            PoHeader header = headerRepo.findByPoKey(poKey)
                    .orElseGet(() -> (poNoLookup != null && !poNoLookup.isBlank())
                            ? headerRepo.findByPoNo(poNoLookup).orElse(null)
                            : null);

            if (header == null) {
                // Save New Header
                header = buildPoHeaderFromDto(hdr);
                header.setSourceSystem("FRONTEND");
                header = headerRepo.save(header);

                if (items != null) {
                    for (PoItemDto m : items) {
                        if (m.getITEM_SRNO() == null || m.getPL_NO() == null
                                || m.getITEM_SRNO().contains("*") || m.getITEM_SRNO().equalsIgnoreCase("null")) continue;
                        PoItem item = buildPoItemFromDto(m, header);
                        item.setSourceSystem("FRONTEND");
                        itemRepo.save(item);
                    }
                }
            } else {
                // Update Existing Header with all incoming fields
                if (hdr.getPOKEY() != null && !hdr.getPOKEY().isBlank()) {
                    header.setPoKey(hdr.getPOKEY());
                }
                if (hdr.getPO_NO() != null && !hdr.getPO_NO().isBlank()) {
                    header.setPoNo(hdr.getPO_NO());
                }
                if (hdr.getL5NO_PO() != null && !hdr.getL5NO_PO().isBlank()) {
                    header.setL5PoNo(hdr.getL5NO_PO());
                }
                if (hdr.getRLY_CD() != null && !hdr.getRLY_CD().isBlank()) {
                    header.setRlyCd(hdr.getRLY_CD());
                }
                if (hdr.getRLY_SHORTNAME() != null && !hdr.getRLY_SHORTNAME().isBlank()) {
                    header.setRlyShortName(hdr.getRLY_SHORTNAME());
                }
                if (hdr.getIMMS_PURCHASER_CODE() != null && !hdr.getIMMS_PURCHASER_CODE().isBlank()) {
                    header.setPurchaserCode(hdr.getIMMS_PURCHASER_CODE());
                }
                if (hdr.getIMMS_PURCHASER_DETAIL() != null && !hdr.getIMMS_PURCHASER_DETAIL().isBlank()) {
                    header.setPurchaserDetail(hdr.getIMMS_PURCHASER_DETAIL());
                }
                if (hdr.getIMMS_VENDOR_CODE() != null && !hdr.getIMMS_VENDOR_CODE().isBlank()) {
                    String v = hdr.getIMMS_VENDOR_CODE();
                    if (!v.startsWith(":")) {
                        v = ":" + v;
                    }
                    header.setVendorCode(v);
                }
                if (hdr.getVENDOR_DETAILS() != null && !hdr.getVENDOR_DETAILS().isBlank()) {
                    header.setVendorDetails(hdr.getVENDOR_DETAILS());
                }
                if (hdr.getFIRM_DETAILS() != null && !hdr.getFIRM_DETAILS().isBlank()) {
                    header.setFirmDetails(hdr.getFIRM_DETAILS());
                }
                if (hdr.getSTOCK_NONSTOCK() != null && !hdr.getSTOCK_NONSTOCK().isBlank()) {
                    header.setStockNonStock(hdr.getSTOCK_NONSTOCK());
                }
                if (hdr.getRLY_NONRLY() != null && !hdr.getRLY_NONRLY().isBlank()) {
                    header.setRlyNonRly(hdr.getRLY_NONRLY());
                }
                if (hdr.getPO_OR_LETTER() != null && !hdr.getPO_OR_LETTER().isBlank()) {
                    header.setPoOrLetter(hdr.getPO_OR_LETTER());
                }
                if (hdr.getPO_STATUS() != null && !hdr.getPO_STATUS().isBlank()) {
                    header.setPoStatus(hdr.getPO_STATUS());
                }
                if (hdr.getINSPECTING_AGENCY() != null && !hdr.getINSPECTING_AGENCY().isBlank()) {
                    header.setInspectingAgency(hdr.getINSPECTING_AGENCY());
                }
                if (hdr.getPO_PDF_PATH() != null && !hdr.getPO_PDF_PATH().isBlank()) {
                    header.setPdfPath(hdr.getPO_PDF_PATH());
                }
                if (hdr.getREGION_CODE() != null && !hdr.getREGION_CODE().isBlank()) {
                    header.setRegionCode(hdr.getREGION_CODE());
                }
                if (hdr.getREMARKS() != null && !hdr.getREMARKS().isBlank()) {
                    header.setRemarks(hdr.getREMARKS());
                }
                if (hdr.getBILL_PAY_OFF() != null && !hdr.getBILL_PAY_OFF().isBlank()) {
                    header.setBillPayOff(hdr.getBILL_PAY_OFF());
                }
                if (hdr.getBILL_PAY_OFF_NAME() != null && !hdr.getBILL_PAY_OFF_NAME().isBlank()) {
                    header.setBillPayOffName(hdr.getBILL_PAY_OFF_NAME());
                }
                if (hdr.getPOI_CD() != null && !hdr.getPOI_CD().isBlank()) {
                    header.setPoiCd(hdr.getPOI_CD());
                }
                if (hdr.getITEM_CAT() != null && !hdr.getITEM_CAT().isBlank()) {
                    header.setItemCat(hdr.getITEM_CAT());
                }
                if (hdr.getITEM_CAT_DESCR() != null && !hdr.getITEM_CAT_DESCR().isBlank()) {
                    header.setItemCatDescr(hdr.getITEM_CAT_DESCR());
                }
                if (hdr.getPO_DT() != null && !hdr.getPO_DT().isBlank()) {
                    header.setPoDate(parseFlexibleDateTime(hdr.getPO_DT()));
                }
                if (hdr.getRECV_DT() != null && !hdr.getRECV_DT().isBlank()) {
                    header.setReceivedDate(parseFlexibleDateTime(hdr.getRECV_DT()));
                }
                header.setIsAmended(true);
                Integer count = header.getAmendmentCount() == null ? 1 : header.getAmendmentCount() + 1;
                header.setAmendmentCount(count);
                headerRepo.save(header);

                // Update / Insert PoItems
                if (items != null) {
                    for (PoItemDto m : items) {
                        if (m.getITEM_SRNO() == null || m.getPL_NO() == null
                                || m.getITEM_SRNO().contains("*") || m.getITEM_SRNO().equalsIgnoreCase("null")) continue;
                        PoItem existingItem = itemRepo.findByPoHeaderAndItemSrNo(header, m.getITEM_SRNO()).orElse(null);
                        if (existingItem != null) {
                            if (m.getPOKEY() != null && !m.getPOKEY().isBlank()) existingItem.setCaseNo(m.getPOKEY());
                            if (m.getPL_NO() != null && !m.getPL_NO().isBlank()) existingItem.setPlNo(m.getPL_NO());
                            if (m.getITEM_DESC() != null && !m.getITEM_DESC().isBlank()) existingItem.setItemDesc(m.getITEM_DESC());
                            if (m.getCONSIGNEE_CD() != null && !m.getCONSIGNEE_CD().isBlank()) existingItem.setConsigneeCd(m.getCONSIGNEE_CD());
                            if (m.getIMMS_CONSIGNEE_CD() != null && !m.getIMMS_CONSIGNEE_CD().isBlank()) existingItem.setImmsConsigneeCd(m.getIMMS_CONSIGNEE_CD());
                            if (m.getIMMS_CONSIGNEE_NAME() != null && !m.getIMMS_CONSIGNEE_NAME().isBlank()) existingItem.setImmsConsigneeName(m.getIMMS_CONSIGNEE_NAME());
                            if (m.getCONSIGNEE_DETAIL() != null && !m.getCONSIGNEE_DETAIL().isBlank()) existingItem.setConsigneeDetail(m.getCONSIGNEE_DETAIL());
                            if (m.getCONSIGNEE_RLY() != null && !m.getCONSIGNEE_RLY().isBlank()) existingItem.setConsigneeRly(m.getCONSIGNEE_RLY());
                            if (m.getCONSIGNEE_RLY_SHORTNAME() != null && !m.getCONSIGNEE_RLY_SHORTNAME().isBlank()) existingItem.setConsigneeRlyShortName(m.getCONSIGNEE_RLY_SHORTNAME());
                            if (m.getP_RLY() != null && !m.getP_RLY().isBlank()) existingItem.setPRly(m.getP_RLY());
                            if (m.getBILL_PAY_OFF() != null && !m.getBILL_PAY_OFF().isBlank()) existingItem.setBillPayOff(m.getBILL_PAY_OFF());
                            if (m.getBILL_PAY_OFF_DESC() != null && !m.getBILL_PAY_OFF_DESC().isBlank()) existingItem.setBillPayOffDesc(m.getBILL_PAY_OFF_DESC());
                            if (m.getBILL_PASS_OFF() != null && !m.getBILL_PASS_OFF().isBlank()) existingItem.setBillPassOff(m.getBILL_PASS_OFF());
                            if (m.getUOM_CD() != null && !m.getUOM_CD().isBlank()) existingItem.setUomCd(m.getUOM_CD());
                            if (m.getUOM() != null && !m.getUOM().isBlank()) existingItem.setUom(m.getUOM());
                            if (m.getQTY() != null) existingItem.setQtyExact(new BigDecimal(m.getQTY().trim().replace(",", "")));
                            if (m.getQTY_CANCELLED() != null) existingItem.setQtyCancelled(new BigDecimal(m.getQTY_CANCELLED()).setScale(0, java.math.RoundingMode.HALF_UP).intValue());
                            if (m.getRATE() != null) existingItem.setRate(bd(m.getRATE()));
                            if (m.getBASIC_VALUE() != null) existingItem.setBasicValue(bd(m.getBASIC_VALUE()));
                            if (m.getSALES_TAX() != null) existingItem.setSalesTax(bd(m.getSALES_TAX()));
                            if (m.getSALES_TAX_PER() != null) existingItem.setSalesTaxPercent(bd(m.getSALES_TAX_PER()));
                            if (m.getVALUE() != null) existingItem.setValue(bd(m.getVALUE()));
                            if (m.getDELV_DT() != null && !m.getDELV_DT().isBlank()) {
                                existingItem.setDeliveryDate(parseFlexibleDeliveryDateTime(m.getDELV_DT()));
                            }
                            if (m.getEXT_DELV_DT() != null && !m.getEXT_DELV_DT().isBlank()) {
                                existingItem.setExtendedDeliveryDate(parseFlexibleDeliveryDateTime(m.getEXT_DELV_DT()));
                            }
                            if (m.getDATETIME() != null && !m.getDATETIME().isBlank()) {
                                existingItem.setCrisTimestamp(parseFlexibleDateTime(m.getDATETIME()));
                            }
                            itemRepo.save(existingItem);
                        } else {
                            PoItem newItem = buildPoItemFromDto(m, header);
                            newItem.setSourceSystem("FRONTEND");
                            itemRepo.save(newItem);
                        }
                    }
                }
            }

            // Always save AmendedPoHeader and AmendedPoItems for full historical audit
            if (items != null && !items.isEmpty()) {
                List<AmendedPoItemDTO> amendDtos = convertPoItemDtosToAmendedDtos(items, poKey);
                AmendedPoHeaderDTO amendHdrDto = convertPoHdrDtoToAmendedHdrDto(hdr);
                AmendedPoHeader amendedHeader = saveAmendedPoHeader(amendDtos, amendHdrDto);
                if (amendedHeader != null) {
                    saveAmendedPoItems(amendedHeader, amendDtos);
                }
            }

            // Record status
            CrisSyncStatus status = statusRepo.findByRefTypeAndRefKey("PO", poKey).orElse(new CrisSyncStatus());
            status.setRefType("PO");
            status.setRefKey(poKey);
            status.setRly(rly);
            status.setStatus("SAVED");
            status.setProcessedAt(LocalDateTime.now());
            statusRepo.save(status);

        } catch (Exception e) {
            CrisSyncStatus status = statusRepo.findByRefTypeAndRefKey("PO", poKey).orElse(new CrisSyncStatus());
            status.setRefType("PO");
            status.setRefKey(poKey);
            status.setRly(rly);
            status.setStatus("FAILED");
            status.setErrorMessage(e.getMessage());
            statusRepo.save(status);
            throw e;
        }
    }

    private List<AmendedPoItemDTO> convertPoItemDtosToAmendedDtos(List<PoItemDto> items, String poKey) {
        List<AmendedPoItemDTO> dtos = new ArrayList<>();
        if (items == null) return dtos;
        for (PoItemDto it : items) {
            if (it == null) continue;
            AmendedPoItemDTO dto = new AmendedPoItemDTO();
            dto.setPoKey(it.getPOKEY() != null ? it.getPOKEY() : poKey);
            dto.setRly(it.getRLY());
            dto.setPoNo(it.getPO_NO());
            dto.setPlNo(it.getPL_NO());
            dto.setItemSrNo(it.getITEM_SRNO());
            dto.setItemDesc(it.getITEM_DESC());
            dto.setConsigneeCd(it.getCONSIGNEE_CD());
            dto.setImmsConsigneeCd(it.getIMMS_CONSIGNEE_CD());
            dto.setImmsConsigneeName(it.getIMMS_CONSIGNEE_NAME());
            dto.setConsigneeDetail(it.getCONSIGNEE_DETAIL());
            dto.setQty(it.getQTY());
            dto.setQtyCancelled(it.getQTY_CANCELLED());
            dto.setRate(it.getRATE());
            dto.setUomCd(it.getUOM_CD());
            dto.setUom(it.getUOM());
            dto.setBasicValue(it.getBASIC_VALUE());
            dto.setSalesTaxPercent(it.getSALES_TAX_PER());
            dto.setSalesTax(it.getSALES_TAX());
            dto.setExciseType(it.getEXCISE_TYPE());
            dto.setExcisePercent(it.getEXCISE_PER());
            dto.setExcise(it.getEXCISE());
            dto.setDiscountType(it.getDISCOUNT_TYPE());
            dto.setDiscountPercent(it.getDISCOUNT_PER());
            dto.setDiscount(it.getDISCOUNT());
            dto.setOtChargeType(it.getOT_CHARGE_TYPE());
            dto.setOtChargePercent(it.getOT_CHARGE_PER());
            dto.setOtherCharges(it.getOTHER_CHARGES());
            dto.setValue(it.getVALUE());
            dto.setDeliveryDate(it.getDELV_DT());
            dto.setExtendedDeliveryDate(it.getEXT_DELV_DT());
            dto.setUserId(it.getUSER_ID());
            dto.setCrisTimestamp(it.getDATETIME());
            dto.setAllocation(it.getALLOCATION());
            dto.setConsigneeRly(it.getCONSIGNEE_RLY());
            dto.setConsigneeRlyShortName(it.getCONSIGNEE_RLY_SHORTNAME());
            dto.setPRly(it.getP_RLY());
            dto.setBillPayOff(it.getBILL_PAY_OFF());
            dto.setBillPayOffDesc(it.getBILL_PAY_OFF_DESC());
            dto.setBillPassOff(it.getBILL_PASS_OFF());
            dtos.add(dto);
        }
        return dtos;
    }

    private AmendedPoHeaderDTO convertPoHdrDtoToAmendedHdrDto(PoHeaderDto hdr) {
        if (hdr == null) return null;
        AmendedPoHeaderDTO dto = new AmendedPoHeaderDTO();
        dto.setPoKey(hdr.getPOKEY());
        dto.setPoNo(hdr.getPO_NO());
        dto.setRlyCd(hdr.getRLY_CD());
        dto.setVendorCode(hdr.getIMMS_VENDOR_CODE());
        dto.setBillPayOff(hdr.getBILL_PAY_OFF());
        dto.setInspectingAgency(hdr.getINSPECTING_AGENCY());
        dto.setPoStatus(hdr.getPO_STATUS());
        dto.setPoDate(hdr.getPO_DT());
        dto.setCrisTimestamp(hdr.getDATETIME());
        return dto;
    }

    private PoHeader buildPoHeaderFromDto(PoHeaderDto m) {

        PoHeader h = new PoHeader();

        h.setPoKey(m.getPOKEY());
        h.setPoNo(m.getPO_NO());
        h.setL5PoNo(m.getL5NO_PO());

        h.setRlyCd(m.getRLY_CD());
        h.setRlyShortName(m.getRLY_SHORTNAME());

        h.setPurchaserCode(m.getIMMS_PURCHASER_CODE());
        h.setPurchaserDetail(m.getIMMS_PURCHASER_DETAIL());

        // h.setVendorCode(m.getIMMS_VENDOR_CODE());

        String vendor = m.getIMMS_VENDOR_CODE();

        if (vendor != null && !vendor.startsWith(":")) {
            vendor = ":" + vendor;
        }

        h.setVendorCode(vendor);
        h.setVendorDetails(m.getVENDOR_DETAILS());
        h.setFirmDetails(m.getFIRM_DETAILS());

        h.setStockNonStock(m.getSTOCK_NONSTOCK());
        h.setRlyNonRly(m.getRLY_NONRLY());
        h.setPoOrLetter(m.getPO_OR_LETTER());

        h.setPoStatus(m.getPO_STATUS());
        h.setInspectingAgency(m.getINSPECTING_AGENCY());
        h.setPdfPath(m.getPO_PDF_PATH());

        h.setRegionCode(m.getREGION_CODE());
        h.setRemarks(m.getREMARKS());

        h.setBillPayOff(m.getBILL_PAY_OFF());
        h.setBillPayOffName(m.getBILL_PAY_OFF_NAME());

        h.setPoiCd(m.getPOI_CD());

        h.setItemCat(m.getITEM_CAT());
        h.setItemCatDescr(m.getITEM_CAT_DESCR());

        if (m.getPO_DT() != null)
            h.setPoDate(parseFlexibleDateTime(m.getPO_DT()));

        if (m.getRECV_DT() != null)
            h.setReceivedDate(parseFlexibleDateTime(m.getRECV_DT()));

        return h;
    }

    private PoItem buildPoItemFromDto(PoItemDto m, PoHeader header) {

        PoItem i = new PoItem();
        i.setPoHeader(header);

        i.setCaseNo(m.getPOKEY());
        i.setItemSrNo(m.getITEM_SRNO());
        i.setPlNo(m.getPL_NO());
        i.setItemDesc(m.getITEM_DESC());

        i.setConsigneeCd(m.getCONSIGNEE_CD());
        i.setImmsConsigneeCd(m.getIMMS_CONSIGNEE_CD());
        i.setImmsConsigneeName(m.getIMMS_CONSIGNEE_NAME());
        i.setConsigneeDetail(m.getCONSIGNEE_DETAIL());

        i.setConsigneeRly(m.getCONSIGNEE_RLY());
        i.setConsigneeRlyShortName(m.getCONSIGNEE_RLY_SHORTNAME());

        i.setPRly(m.getP_RLY());

        i.setBillPayOff(m.getBILL_PAY_OFF());
        i.setBillPayOffDesc(m.getBILL_PAY_OFF_DESC());
        i.setBillPassOff(m.getBILL_PASS_OFF());

        i.setUomCd(m.getUOM_CD());
        i.setUom(m.getUOM());

        if (m.getQTY() != null)
            i.setQtyExact(new BigDecimal(m.getQTY().trim().replace(",", "")));

        if (m.getQTY_CANCELLED() != null)
            i.setQtyCancelled(
                    new BigDecimal(m.getQTY_CANCELLED()).setScale(0, java.math.RoundingMode.HALF_UP).intValue());

        i.setRate(bd(m.getRATE()));
        i.setBasicValue(bd(m.getBASIC_VALUE()));
        i.setSalesTaxPercent(bd(m.getSALES_TAX_PER()));
        i.setSalesTax(bd(m.getSALES_TAX()));
        i.setDiscountType(m.getDISCOUNT_TYPE());
        i.setDiscountPercent(bd(m.getDISCOUNT_PER()));
        i.setDiscount(bd(m.getDISCOUNT()));
        i.setValue(bd(m.getVALUE()));

        if (m.getDELV_DT() != null)
            i.setDeliveryDate(parseFlexibleDeliveryDateTime(m.getDELV_DT()));

        if (m.getEXT_DELV_DT() != null)
            i.setExtendedDeliveryDate(parseFlexibleDeliveryDateTime(m.getEXT_DELV_DT()));

        if (m.getDATETIME() != null)
            i.setCrisTimestamp(parseFlexibleDateTime(m.getDATETIME()));

        i.setAllocation(m.getALLOCATION());
        i.setUserId(m.getUSER_ID());

        return i;
    }

    private LocalDateTime parseFlexibleDateTime(String str) {
        if (str == null || str.isBlank()) return null;
        str = str.trim();
        String[] patterns = {
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy",
            "yyyy-MM-dd HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss.SS",
            "yyyy-MM-dd HH:mm:ss.S",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm",
            "dd-MM-yyyy"
        };
        for (String pat : patterns) {
            try {
                if (pat.contains("HH") || pat.contains("T")) {
                    return LocalDateTime.parse(str, DateTimeFormatter.ofPattern(pat));
                } else {
                    return LocalDate.parse(str, DateTimeFormatter.ofPattern(pat)).atStartOfDay();
                }
            } catch (Exception ignored) {}
        }
        try {
            return LocalDateTime.parse(str);
        } catch (Exception ignored) {}
        try {
            return LocalDate.parse(str).atStartOfDay();
        } catch (Exception ignored) {}
        return null;
    }

    private LocalDateTime parseFlexibleDeliveryDateTime(String str) {
        LocalDateTime dt = parseFlexibleDateTime(str);
        if (dt != null && dt.getHour() == 0 && dt.getMinute() == 0 && dt.getSecond() == 0) {
            return dt.toLocalDate().atTime(23, 59, 0);
        }
        return dt;
    }

    private LocalDate parseFlexibleLocalDate(String str) {
        LocalDateTime ldt = parseFlexibleDateTime(str);
        return ldt != null ? ldt.toLocalDate() : null;
    }

    private static final DateTimeFormatter PO_DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter TS_FMT = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .optionalStart()
            .appendPattern(".S")
            .optionalEnd()
            .toFormatter();

    private BigDecimal bd(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        if (s.isEmpty() || s.equalsIgnoreCase("null")) return null;
        try {
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    // Quantity exactly as received ("10.18", "1,250.5"); null if blank or not a number
    private BigDecimal parseDecimalQty(Object o) {
        if (o == null) return null;
        String s = o.toString().trim().replace(",", "");
        if (s.isEmpty() || s.equalsIgnoreCase("null")) return null;
        try {
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private Integer parseInteger(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        if (s.isEmpty() || s.equalsIgnoreCase("null")) return null;
        try {
            return new BigDecimal(s).setScale(0, java.math.RoundingMode.HALF_UP).intValue();
        } catch (Exception e) {
            return null;
        }
    }

    private String getVendorRole(String itemCatDescr) {
        if (itemCatDescr == null)
            return "Vendor";

        String cat = itemCatDescr.trim().toLowerCase();
        if (cat.contains("sleeper")) {
            return "Sleeper Vendor";
        } else if (cat.contains("rail pad") || cat.contains("railpad") || cat.contains("pad")) {
            return "Rail Vendor";
        } else {
            return "Vendor";
        }
    }

    @Transactional
    public void createVendorIfNotExists(PoHeaderDto hdr) {

        String rawVendorCode = hdr.getIMMS_VENDOR_CODE();
        if (rawVendorCode == null || rawVendorCode.isBlank()) return;

        String cleanCode = rawVendorCode.replace(":", "");
        String colonCode = ":" + cleanCode;
        String vendorCode = cleanCode;

        // Check if Vendor or User already exists under any colon format
        boolean vendorExists = vendorMasterRepository.findByVendorCode(cleanCode).isPresent()
                || vendorMasterRepository.findByVendorCode(colonCode).isPresent()
                || vendorMasterRepository.findByVendorCode(rawVendorCode).isPresent();

        boolean userExists = userMasterRepository.existsByUserName(cleanCode)
                || userMasterRepository.existsByUserName(colonCode)
                || userMasterRepository.existsByUserName(rawVendorCode);

        if (vendorExists && userExists) {
            return;
        }

        // Determine Role
        String role = getVendorRole(hdr.getITEM_CAT_DESCR());

        // Create User
        userRequestDto dto = new userRequestDto();
        dto.setUserName(vendorCode);
        dto.setPassword("Vendor@123"); // better default
        dto.setEmail(vendorCode + "@vendor.local");
        dto.setMobileNumber(null);
        dto.setRoleNames(List.of(role));
        dto.setStatus("Active");

        dto.setCreatedBy("CRIS");
        dto.setEmployeeId(null);
        dto.setClusterName(null);
        dto.setRegionName(null);
        dto.setPriority(null);
        dto.setIeUserIds(null);

        userService.createUser(dto);

        // Fetch user
        Optional<UserMaster> userOpt = userMasterRepository.findFirstByUserName(vendorCode);

        if (userOpt.isEmpty())
            return;

        Integer userId = userOpt.get().getUserId();

        // Fetch role
        Optional<RoleMaster> roleOpt = roleMasterRepository.findByRoleName(role);

        if (roleOpt.isEmpty())
            return; // avoid NPE

        RoleMaster roleEntity = roleOpt.get();

        // Check mapping exists
        boolean existsMapping = userRoleMasterRepository.existsByUserIdAndRoleId(
                userId, roleEntity.getRoleId());

        // Save mapping
        if (!existsMapping) {
            UserRoleMaster urm = new UserRoleMaster();
            urm.setUserId(userId);
            urm.setRoleId(roleEntity.getRoleId());
            urm.setCreatedBy("CRIS");

            userRoleMasterRepository.save(urm);
        }
    }

    /*
     * @Transactional
     * public void saveMaFromFrontend(MaRequestDto request) {
     * 
     * MaHeaderDto hdr = request.getMMP_POMA_HDR();
     * List<MaDetailDto> dtls = request.getMMP_POMA_DTL();
     * 
     * if (hdr == null) throw new RuntimeException("Header missing");
     * if (dtls == null || dtls.isEmpty()) throw new
     * RuntimeException("Details missing");
     * 
     * String maKey = hdr.getMAKEY();
     * if (maKey == null || maKey.isBlank())
     * throw new RuntimeException("MAKEY is mandatory");
     * 
     * if (statusRepo.existsByRefTypeAndRefKey("MA", maKey)) {
     * throw new RuntimeException("Already processed");
     * }
     * 
     * CrisSyncStatus status = new CrisSyncStatus();
     * status.setRefType("MA");
     * status.setRefKey(maKey);
     * status.setRly(hdr.getRLY());
     * status.setStatus("FETCHED");
     * status.setFetchedAt(LocalDateTime.now());
     * 
     * statusRepo.save(status);
     * 
     * try {
     * 
     * if (poMaHeaderRepository.existsByMaKey(maKey)) {
     * throw new RuntimeException("Already exists in DB");
     * }
     * 
     * PoMaHeader h = new PoMaHeader();
     * 
     * 
     * h.setMaKey(maKey);
     * h.setRly(hdr.getRLY());
     * h.setPoKey(hdr.getPOKEY());
     * h.setPoNo(hdr.getPO_NO());
     * h.setMaNo(hdr.getMA_NO());
     * h.setSubject(hdr.getSUBJECT());
     * 
     * 
     * h.setMaType(hdr.getMA_TYPE());
     * h.setVcode(hdr.getVCODE());
     * h.setRemarks(hdr.getREMARKS());
     * h.setMaSignOff(hdr.getMA_SIGN_OFF());
     * h.setStatus(hdr.getSTATUS());
     * h.setPurDiv(hdr.getPUR_DIV());
     * h.setPurSec(hdr.getPUR_SEC());
     * h.setPoMaSrno(hdr.getPO_MA_SRNO());
     * h.setPublishFlag(hdr.getPUBLISH_FLAG());
     * 
     * 
     * h.setRefNo(hdr.getREF_NO());
     * h.setRequestId(hdr.getREQUEST_ID());
     * 
     * h.setAuthSeq(hdr.getAUTH_SEQ());
     * h.setAuthSeqFin(hdr.getAUTH_SEQ_FIN());
     * 
     * h.setCurUser(hdr.getCURUSER());
     * h.setCurUserInd(hdr.getCURUSER_IND());
     * 
     * h.setSignId(hdr.getSIGN_ID());
     * h.setReqId(hdr.getREQ_ID());
     * 
     * h.setRecInd(hdr.getREC_IND());
     * h.setFlag(hdr.getFLAG());
     * h.setReqFlag(hdr.getREQ_FLAG());
     * 
     * 
     * if (hdr.getMA_DATE() != null && !hdr.getMA_DATE().isBlank())
     * h.setMaDate(LocalDate.parse(hdr.getMA_DATE()));
     * 
     * if (hdr.getMAKEY_DATE() != null && !hdr.getMAKEY_DATE().isBlank())
     * h.setMaKeyDate(LocalDate.parse(hdr.getMAKEY_DATE()));
     * 
     * if (hdr.getREF_DATE() != null && !hdr.getREF_DATE().isBlank())
     * h.setRefDate(LocalDate.parse(hdr.getREF_DATE()));
     * 
     * 
     * if (hdr.getOLD_PO_VALUE() != null && !hdr.getOLD_PO_VALUE().isBlank())
     * h.setOldPoValue(new BigDecimal(hdr.getOLD_PO_VALUE()));
     * 
     * if (hdr.getNEW_PO_VALUE() != null && !hdr.getNEW_PO_VALUE().isBlank())
     * h.setNewPoValue(new BigDecimal(hdr.getNEW_PO_VALUE()));
     * 
     * // SAVE HEADER
     * poMaHeaderRepository.save(h);
     * 
     * 
     * List<PoMaDetail> detailList = new ArrayList<>();
     * 
     * for (MaDetailDto m : dtls) {
     * 
     * PoMaDetail d = new PoMaDetail();
     * 
     * d.setMaHeader(h);
     * d.setMaKey(m.getMAKEY());
     * d.setRly(m.getRLY());
     * d.setSlno(m.getSLNO());
     * d.setMaFld(m.getMA_FLD());
     * d.setMaFldDescr(m.getMA_FLD_DESCR());
     * d.setOldValue(m.getOLD_VALUE());
     * d.setNewValue(m.getNEW_VALUE());
     * 
     * d.setNewValueInd(m.getNEW_VALUE_IND());
     * d.setNewValueFlag(m.getNEW_VALUE_FLAG());
     * d.setPlNo(m.getPL_NO());
     * d.setPoSr(m.getPO_SR());
     * 
     * d.setCondSlno(m.getCOND_SLNO());
     * d.setCondCode(m.getCOND_CODE());
     * d.setMaSrNo(m.getMA_SR_NO());
     * d.setStatus(m.getSTATUS());
     * 
     * d.setExpSr(m.getEXP_SR());
     * d.setExpCode(m.getEXP_CODE());
     * d.setCondNo(m.getCOND_NO());
     * 
     * if (m.getORIG_DP() != null && !m.getORIG_DP().isBlank())
     * d.setOrigDp(LocalDate.parse(m.getORIG_DP()));
     * 
     * d.setPaymentYear(m.getPAYMENT_YEAR());
     * d.setNewPosrData(m.getNEW_POSR_DATA());
     * d.setRefPono(m.getREF_PONO());
     * d.setConsigneeRly(m.getCONSIGNEE_RLY());
     * 
     * detailList.add(d);
     * }
     * 
     * poMaDetailRepository.saveAll(detailList);
     * 
     * status.setStatus("SAVED");
     * status.setProcessedAt(LocalDateTime.now());
     * statusRepo.save(status);
     * 
     * } catch (Exception e) {
     * 
     * status.setStatus("FAILED");
     * status.setErrorMessage(e.getMessage());
     * statusRepo.save(status);
     * 
     * throw e;
     * }
     * }
     */

    /*
     * @Transactional
     * public void saveMaPo(MaPoRequestDTO request) {
     * 
     * MaPoHeaderDTO hdr =
     * request.getData().getMmpPomaHdr();
     * 
     * PoMaHeader header = new PoMaHeader();
     * 
     * BeanUtils.copyProperties(hdr, header);
     * 
     * if (hdr.getMaDate() != null) {
     * header.setMaDate(LocalDate.parse(hdr.getMaDate()));
     * }
     * 
     * if (hdr.getRefDate() != null) {
     * header.setRefDate(LocalDate.parse(hdr.getRefDate()));
     * }
     * 
     * if (hdr.getMaKeyDate() != null) {
     * header.setMaKeyDate(LocalDate.parse(hdr.getMaKeyDate()));
     * }
     * 
     * if (hdr.getVetDate() != null) {
     * header.setVetDate(LocalDate.parse(hdr.getVetDate()));
     * }
     * 
     * PoMaHeader savedHeader =
     * poMaHeaderRepository.save(header);
     * 
     * List<PoMaDetail> items =
     * request.getData()
     * .getMmpPomaDtl()
     * .stream()
     * .map(dto -> {
     * 
     * PoMaDetail item = new PoMaDetail();
     * 
     * BeanUtils.copyProperties(
     * dto,
     * item);
     * 
     * item.setMaPoHeader(
     * savedHeader);
     * 
     * return item;
     * })
     * .toList();
     * 
     * poMaDetailRepository.saveAll(items);
     * }
     * 
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveMaPo(MaPoRequestDTO request) {

        try {
            if (request == null || request.getData() == null) {
                throw new RuntimeException("Request data cannot be empty");
            }

            // 1. Resolve poKey from any available field (MmpPomaHdr or PoDtl)
            String poKey = null;
            if (request.getData().getMmpPomaHdr() != null && request.getData().getMmpPomaHdr().getPoKey() != null && !request.getData().getMmpPomaHdr().getPoKey().isBlank()) {
                poKey = request.getData().getMmpPomaHdr().getPoKey();
            } else if (request.getData().getPoDtl() != null && !request.getData().getPoDtl().isEmpty() && request.getData().getPoDtl().get(0).getPoKey() != null) {
                poKey = request.getData().getPoDtl().get(0).getPoKey();
            }

            // 2. Fetch or auto-create base PoHeader if poKey is present
            PoHeader poHeader = null;
            if (poKey != null) {
                poHeader = headerRepo.findByPoKey(poKey).orElse(null);
            }

            if (poHeader == null && poKey != null) {
                poHeader = new PoHeader();
                poHeader.setPoKey(poKey);
                if (request.getData().getPoHdr() != null) {
                    AmendedPoHeaderDTO ph = request.getData().getPoHdr();
                    if (ph.getPoNo() != null) poHeader.setPoNo(ph.getPoNo());
                    if (ph.getRlyCd() != null) poHeader.setRlyCd(ph.getRlyCd());
                    if (ph.getVendorCode() != null) poHeader.setVendorCode(ph.getVendorCode());
                    if (ph.getBillPayOff() != null) poHeader.setBillPayOff(ph.getBillPayOff());
                    if (ph.getInspectingAgency() != null) poHeader.setInspectingAgency(ph.getInspectingAgency());
                    if (ph.getPoStatus() != null) poHeader.setPoStatus(ph.getPoStatus());
                    if (ph.getPoDate() != null) poHeader.setPoDate(parseFlexibleDateTime(ph.getPoDate()));
                }
                if (request.getData().getPoDtl() != null && !request.getData().getPoDtl().isEmpty()) {
                    AmendedPoItemDTO firstItem = request.getData().getPoDtl().get(0);
                    if (poHeader.getRlyCd() == null) poHeader.setRlyCd(firstItem.getRly());
                    if (poHeader.getBillPayOff() == null) poHeader.setBillPayOff(firstItem.getBillPayOff());
                } else if (request.getData().getMmpPomaDtl() != null && !request.getData().getMmpPomaDtl().isEmpty()) {
                    MaPoItemDTO firstItem = request.getData().getMmpPomaDtl().get(0);
                    if (poHeader.getRlyCd() == null) poHeader.setRlyCd(firstItem.getRly());
                }
                if (poHeader.getPoNo() == null && request.getData().getMmpPomaHdr() != null && request.getData().getMmpPomaHdr().getPoNo() != null) {
                    poHeader.setPoNo(request.getData().getMmpPomaHdr().getPoNo());
                }
                poHeader.setSourceSystem("CRIS_MA");
                poHeader = headerRepo.save(poHeader);
            } else if (poHeader != null) {
                if (poHeader.getPoDate() == null && request.getData().getPoHdr() != null && request.getData().getPoHdr().getPoDate() != null) {
                    poHeader.setPoDate(parseFlexibleDateTime(request.getData().getPoHdr().getPoDate()));
                    headerRepo.save(poHeader);
                }
            }

            // ======================================
            // SAVE MA HEADER
            // ======================================
            PoMaHeader savedMaHeader = saveMaHeader(
                    request.getData() != null ? request.getData().getMmpPomaHdr() : null,
                    request);

            // ======================================
            // SAVE MA DETAILS
            // ======================================

            saveMaDetails(
                    savedMaHeader,
                    request.getData() != null ? request.getData().getMmpPomaDtl() : null,
                    request.getData() != null ? request.getData().getPoDtl() : null);

            // ======================================
            // SAVE AMENDED HEADER & ITEMS IF PRESENT
            // ======================================

            if (request.getData() != null && request.getData().getPoDtl() != null && !request.getData().getPoDtl().isEmpty()) {
                List<AmendedPoItemDTO> validPoDtls = request.getData().getPoDtl().stream()
                        .filter(it -> it != null 
                                && it.getItemSrNo() != null 
                                && !it.getItemSrNo().isBlank()
                                && !it.getItemSrNo().contains("*")
                                && !it.getItemSrNo().equalsIgnoreCase("null")
                                && (it.getPlNo() == null || !it.getPlNo().contains("*")))
                        .collect(java.util.stream.Collectors.toList());

                if (!validPoDtls.isEmpty()) {
                    AmendedPoHeader amendedHeader = saveAmendedPoHeader(validPoDtls, request.getData().getPoHdr());
                    if (amendedHeader != null) {
                        saveAmendedPoItems(amendedHeader, validPoDtls);
                        syncPoHeader(amendedHeader);
                        // amendment_po_item.qty is a whole number, so pass the exact quantities
                        // received (e.g. 10.18) straight through to po_item
                        Map<String, BigDecimal> exactQtyBySr = new java.util.HashMap<>();
                        for (AmendedPoItemDTO it : validPoDtls) {
                            BigDecimal q = parseDecimalQty(it.getQty());
                            if (q != null) exactQtyBySr.put(it.getItemSrNo().trim(), q);
                        }
                        syncPoItems(amendedHeader, exactQtyBySr);
                    }
                }
            }

            // ======================================
            // UPDATE LIVE PO HEADER & DELIVERY DATES
            // ======================================

            if (poHeader == null) {
                poHeader = findPoHeaderByPoKeyOrPoNo(savedMaHeader.getPoKey(), savedMaHeader.getPoNo());
            }

            if (poHeader != null) {
                updateAmendmentStatus(poHeader, savedMaHeader);
            }

            applyMaAmendmentsToPo(savedMaHeader);

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException(
                    "Failed to save MA PO: " + e.getMessage(),
                    e);
        }
    }

    private void updateAmendmentStatus(
            PoHeader poHeader,
            PoMaHeader maHeader) {

        if (poHeader == null) {
            return;
        }

        poHeader.setIsAmended(true);

        Integer count = poHeader.getAmendmentCount() == null
                ? 0
                : poHeader.getAmendmentCount();

        poHeader.setAmendmentCount(
                count + 1);

        if (maHeader != null) {
            if (maHeader.getMaNo() != null) {
                poHeader.setLastAmendmentNo(
                        maHeader.getMaNo());
            }

            if (maHeader.getMaDate() != null) {
                poHeader.setLastAmendmentDate(
                        maHeader.getMaDate()
                                .atStartOfDay());
            }
        }

        headerRepo.save(poHeader);
    }

    private PoHeader findPoHeaderByPoKeyOrPoNo(String poKey, String poNo) {
        if (poKey != null && !poKey.isBlank()) {
            Optional<PoHeader> opt = headerRepo.findFirstByPoKey(poKey.trim());
            if (opt.isPresent()) return opt.get();
            opt = headerRepo.findFirstByPoNo(poKey.trim());
            if (opt.isPresent()) return opt.get();
        }
        if (poNo != null && !poNo.isBlank()) {
            Optional<PoHeader> opt = headerRepo.findFirstByPoNo(poNo.trim());
            if (opt.isPresent()) return opt.get();
            opt = headerRepo.findFirstByPoKey(poNo.trim());
            if (opt.isPresent()) return opt.get();
        }
        return null;
    }

    private void applyMaAmendmentsToPo(PoMaHeader maHeader) {
        if (maHeader == null) {
            return;
        }

        String poKey = maHeader.getPoKey();
        String poNo = maHeader.getPoNo();

        PoHeader poHeader = null;
        try {
            poHeader = findPoHeaderByPoKeyOrPoNo(poKey, poNo);
        } catch (Exception ignored) {}

        if (poHeader == null) return;

        // 1. Update overall PO Value if provided in header
        if (maHeader.getNewPoValue() != null && !maHeader.getNewPoValue().isBlank()) {
            try {
                // If PO header tracking is needed
            } catch (Exception ignored) {}
        }

        List<PoItem> items = itemRepo.findByPoHeader(poHeader);
        if (items == null) {
            items = new ArrayList<>();
        }

        List<PoMaDetail> details = maHeader.getItems();
        if (details == null || details.isEmpty()) {
            if (maHeader.getMaKey() != null && !maHeader.getMaKey().isBlank()) {
                details = poMaDetailRepository.findByMaKey(maHeader.getMaKey());
            } else if (poNo != null && !poNo.isBlank()) {
                details = poMaDetailRepository.findByMaPoHeaderPoNo(poNo);
            }
        }

        if (details == null || details.isEmpty()) {
            return;
        }

        for (PoMaDetail d : details) {
            String maFld = d.getMaFld();
            String maFldDescr = d.getMaFldDescr();
            String poSr = d.getPoSr();
            String maSrNo = d.getMaSrNo();

            // Determine effective item serial number:
            // Use poSr only. If poSr is "***" or blank, treat as wildcard → update ALL items under the PO.
            // maSrNo fallback removed: a wildcard poSr means the amendment applies to all PO serial numbers.
            String effectiveSr = null;
            if (isValidSrNo(poSr)) {
                effectiveSr = poSr.trim();
            }

            // If poSr is wildcard ("***") or null/blank, the amendment applies to ALL items under the PO
            boolean isWildcard = (poSr == null || poSr.isBlank() || poSr.contains("*") || poSr.equalsIgnoreCase("ALL"));

            // -------------------------------------------------------------
            // A. Delivery Period / Extended Delivery Date Update
            // -------------------------------------------------------------
            // DPST = "Delivery Period Start" (start of the DP window) – never the expected / extended delivery date
            boolean isDpStart = isMatch(maFld, "DPST") || containsAny(maFldDescr, "start");
            boolean isDp = !isDpStart && (isMatch(maFld, "DP", "DELV_DT", "EXT_DELV_DT")
                    || containsAny(maFldDescr, "delivery period", "delivery date", "ext dp", "dp"));

            if (isDp && d.getNewValue() != null && !d.getNewValue().isBlank()) {
                LocalDate parsedDate = VendorPoServiceImpl.parseDateFromMaValue(d.getNewValue());
                if (parsedDate != null) {
                    for (PoItem item : items) {
                        // Skip bogus items
                        if (item.getItemSrNo() != null && item.getItemSrNo().contains("*")) {
                            continue;
                        }

                        boolean matches = false;
                        if (effectiveSr != null) {
                            matches = isPoSrMatch(effectiveSr, item.getItemSrNo());
                        } else if (isWildcard || items.size() == 1) {
                            matches = true;
                        }

                        if (matches) {
                            item.setExtendedDeliveryDate(parsedDate.atTime(23, 59, 0));
                            itemRepo.save(item);
                            System.out.println("[MA Sync] Updated PoItem EDP to " + parsedDate + " (23:59:00) for item_sr_no: " + item.getItemSrNo());
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // B. Order Quantity Amendment
            // -------------------------------------------------------------
            boolean isQty = isMatch(maFld, "QTY", "ORD_QTY", "QUANTITY")
                    || containsAny(maFldDescr, "order qty", "quantity", "qty", "allotment");

            if (isQty && d.getNewValue() != null && !d.getNewValue().isBlank()) {
                try {
                    // Keep the amended quantity exactly as CRIS sends it (e.g. 10.18), no rounding
                    BigDecimal newQty = new BigDecimal(d.getNewValue().trim().replace(",", ""));
                    for (PoItem item : items) {
                        if (item.getItemSrNo() != null && item.getItemSrNo().contains("*")) {
                            continue;
                        }

                        boolean matches = false;
                        if (effectiveSr != null) {
                            matches = isPoSrMatch(effectiveSr, item.getItemSrNo());
                        } else if (isWildcard || items.size() == 1) {
                            matches = true;
                        }

                        if (matches) {
                            item.setQtyExact(newQty);
                            itemRepo.save(item);
                            System.out.println("[MA Sync] Updated PoItem Qty to " + newQty + " for item_sr_no: " + item.getItemSrNo());
                        }
                    }
                } catch (Exception e) {
                    System.err.println("[MA Sync] Failed to parse QTY value: " + d.getNewValue() + " -> " + e.getMessage());
                }
            }

            // -------------------------------------------------------------
            // B2. Consignee change (CONS): NEW_POSR_DATA = "<consignee rly>:<consignee code>",
            //     NEW_VALUE = "Consignee changed to 014643-SSE/P.WAY/DEPOT/KZJ ( Consignee Rly: .. )"
            // -------------------------------------------------------------
            boolean isConsignee = isMatch(maFld, "CONS") || "consignee".equalsIgnoreCase(maFldDescr == null ? null : maFldDescr.trim());
            if (isConsignee) {
                String[] cons = parseConsigneeChange(d.getNewPoSrData(), d.getNewValue());
                if (cons[1] != null) {
                    for (PoItem item : items) {
                        if (item.getItemSrNo() != null && item.getItemSrNo().contains("*")) continue;
                        boolean matches = effectiveSr != null ? isPoSrMatch(effectiveSr, item.getItemSrNo())
                                : (isWildcard || items.size() == 1);
                        if (!matches) continue;
                        // Same fields a PO sync fills: IMMS code + name, consignee detail (name), railway; consignee_cd untouched
                        item.setImmsConsigneeCd(cons[1]);
                        if (cons[2] != null) {
                            item.setImmsConsigneeName(cons[2]);
                            item.setConsigneeDetail(cons[2]);
                        }
                        if (cons[0] != null) item.setConsigneeRly(cons[0]);
                        itemRepo.save(item);
                        System.out.println("[MA Sync] Updated PoItem consignee to " + cons[1] + " for item_sr_no: " + item.getItemSrNo());
                    }
                } else {
                    System.err.println("[MA Sync] Could not read the new consignee from: " + d.getNewPoSrData() + " / " + d.getNewValue());
                }
            }

            // -------------------------------------------------------------
            // C. New PO Item Added (NEW / New P.O.Sr.No. / NEW_POSR_DATA)
            // -------------------------------------------------------------
            // NEWO = new PO serial added against the option clause (e.g. +30% option)
            boolean isNewItem = isMatch(maFld, "NEW", "NEWO", "NEW_POSR", "NEW_ITEM")
                    || containsAny(maFldDescr, "new p.o.sr", "new po sr", "new posr", "new item", "new sr");

            if (isNewItem) {
                String targetSrNo = (poSr != null && !poSr.isBlank()) ? poSr : d.getSlNo();
                boolean alreadyExists = items.stream().anyMatch(it -> isPoSrMatch(targetSrNo, it.getItemSrNo()));

                if (!alreadyExists && d.getNewPoSrData() != null && !d.getNewPoSrData().isBlank()) {
                    PoItem newItem = parseAndBuildNewPoItem(d.getNewPoSrData(), poHeader, targetSrNo, d.getPlNo());
                    if (newItem != null) {
                        PoItem savedItem = itemRepo.save(newItem);
                        items.add(savedItem);
                        System.out.println("[MA Sync] Created new PoItem " + savedItem.getItemSrNo() + " (Qty: " + savedItem.getQty() + ") for PO " + poHeader.getPoNo());
                    }
                }
            }
        }
    }

    /**
     * New consignee of a CONS amendment: [0] consignee railway, [1] consignee code, [2] consignee name.
     * Code / railway from NEW_POSR_DATA ("07:014643"); name (and code as fallback) from NEW_VALUE
     * ("Consignee changed to 014643-SSE/P.WAY/DEPOT/KZJ ( Consignee Rly:  )").
     */
    private String[] parseConsigneeChange(String newPoSrData, String newValue) {
        String rly = null;
        String code = null;
        String name = null;
        if (newPoSrData != null && !newPoSrData.isBlank()) {
            String[] t = newPoSrData.trim().split(":", -1);
            if (t.length >= 2) {
                rly = t[0].isBlank() ? null : t[0].trim();
                code = t[1].isBlank() ? null : t[1].trim();
            } else if (!t[0].isBlank()) {
                code = t[0].trim();
            }
        }
        if (newValue != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(?i)changed to\\s*([0-9A-Za-z]+)\\s*-\\s*(.*?)\\s*(\\(|$)").matcher(newValue);
            if (m.find()) {
                if (code == null) code = m.group(1).trim();
                if (!m.group(2).isBlank()) name = m.group(2).trim();
            }
        }
        return new String[]{rly, code, name};
    }

    private PoItem parseAndBuildNewPoItem(String rawData, PoHeader poHeader, String defaultPoSr, String defaultPlNo) {
        if (rawData == null || rawData.isBlank()) return null;

        try {
            String[] tokens = rawData.split(":", -1);

            PoItem item = new PoItem();
            item.setPoHeader(poHeader);
            item.setRly(poHeader.getRlyCd());
            item.setCaseNo(poHeader.getCaseNo());
            item.setSourceSystem("CRIS_MA");

            // Token 0: Item Sr No (e.g., "002")
            String srNo = (tokens.length > 0 && !tokens[0].isBlank()) ? tokens[0].trim() : defaultPoSr;
            item.setItemSrNo(srNo);

            // Token 1: PL No (e.g., "601601162462")
            String plNo = (tokens.length > 1 && !tokens[1].isBlank()) ? tokens[1].trim() : defaultPlNo;
            item.setPlNo(plNo);

            // Token 2 & 3: Allocation / Indent Ref
            if (tokens.length > 2 && !tokens[2].isBlank()) item.setAllocation(tokens[2].trim());

            // Token 4: Consignee Code (e.g., "039429") – stored like a PO sync (IMMS code); name / railway taken from
            // another serial of the same PO with that consignee, when there is one
            if (tokens.length > 4 && !tokens[4].isBlank()) {
                String consCd = tokens[4].trim();
                item.setImmsConsigneeCd(consCd);
                itemRepo.findByPoHeader(poHeader).stream()
                        .filter(it -> consCd.equals(it.getImmsConsigneeCd() == null ? null : it.getImmsConsigneeCd().trim()))
                        .findFirst()
                        .ifPresent(src -> {
                            item.setImmsConsigneeName(src.getImmsConsigneeName());
                            item.setConsigneeDetail(src.getConsigneeDetail());
                            item.setConsigneeRly(src.getConsigneeRly());
                            item.setConsigneeRlyShortName(src.getConsigneeRlyShortName());
                        });
            }

            // Token 5: Order Qty (e.g., "400000")
            if (tokens.length > 5 && !tokens[5].isBlank()) {
                try {
                    item.setQtyExact(new BigDecimal(tokens[5].trim().replace(",", "")));
                } catch (Exception ignored) {}
            }

            // Token 6: UOM code (e.g., "01"); the unit name is taken from the PO's other serials with the same code
            if (tokens.length > 6 && !tokens[6].isBlank()) {
                String uomCd = tokens[6].trim();
                item.setUomCd(uomCd);
                item.setUom(itemRepo.findByPoHeader(poHeader).stream()
                        .filter(it -> uomCd.equals(it.getUomCd() == null ? null : it.getUomCd().trim()) && it.getUom() != null && !it.getUom().isBlank())
                        .map(PoItem::getUom).findFirst().orElse(uomCd));
            }

            // Token 8: Delivery Date / EDP (e.g., "14/07/27")
            if (tokens.length > 8 && !tokens[8].isBlank()) {
                LocalDate edp = VendorPoServiceImpl.parseDateFromMaValue(tokens[8]);
                if (edp != null) {
                    item.setExtendedDeliveryDate(edp.atTime(23, 59, 0));
                    item.setDeliveryDate(edp.atTime(23, 59, 0));
                }
            }

            // Token 12: Basic Rate (e.g., "105.6")
            if (tokens.length > 12 && !tokens[12].isBlank()) {
                try {
                    item.setRate(new BigDecimal(tokens[12].trim().replace(",", "")));
                } catch (Exception ignored) {}
            }

            // Token 13: Sales Tax / GST % (e.g., "18")
            if (tokens.length > 13 && !tokens[13].isBlank()) {
                try {
                    item.setSalesTaxPercent(new BigDecimal(tokens[13].trim().replace(",", "")));
                } catch (Exception ignored) {}
            }

            // Token 19: Total Item Value (e.g., "2060280" = the PO value increase); token 18 is a flag ("U")
            if (tokens.length > 19 && !tokens[19].isBlank()) {
                try {
                    item.setValue(new BigDecimal(tokens[19].trim().replace(",", "")));
                } catch (Exception ignored) {}
            }

            // Token 26: Original Delivery Date (if present, e.g. "03/01/27"); otherwise the DP of token 8 is kept
            if (tokens.length > 26 && !tokens[26].isBlank()) {
                LocalDate odp = VendorPoServiceImpl.parseDateFromMaValue(tokens[26]);
                if (odp != null) {
                    item.setDeliveryDate(odp.atTime(23, 59, 0));
                }
            }

            return item;
        } catch (Exception e) {
            System.err.println("[MA Sync] Error parsing NEW_POSR_DATA: " + rawData + " -> " + e.getMessage());
            return null;
        }
    }

    private boolean isMatch(String val, String... candidates) {
        if (val == null) return false;
        String clean = val.trim();
        for (String c : candidates) {
            if (clean.equalsIgnoreCase(c)) return true;
        }
        return false;
    }

    private boolean containsAny(String descr, String... keywords) {
        if (descr == null) return false;
        String lower = descr.toLowerCase();
        for (String kw : keywords) {
            if (lower.contains(kw.toLowerCase())) return true;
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

    private int tryParseInt(String val) {
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    private PoMaHeader saveMaHeader(MaPoHeaderDTO hdr, MaPoRequestDTO request) {
        PoMaHeader header = null;

        String maKey = hdr != null ? hdr.getMaKey() : null;
        if ((maKey == null || maKey.isBlank()) && request != null && request.getData() != null && request.getData().getMmpPomaHdr() != null) {
            maKey = request.getData().getMmpPomaHdr().getMaKey();
        }

        if (maKey != null && !maKey.isBlank()) {
            Optional<PoMaHeader> opt = poMaHeaderRepository.findFirstByMaKey(maKey.trim());
            if (opt.isPresent()) {
                header = opt.get();
            }
        }
        if (header == null) {
            header = new PoMaHeader();
        }

        if (hdr != null) {
            header.setRly(hdr.getRly());
            header.setMaKey(hdr.getMaKey());
            header.setPoKey(hdr.getPoKey());
            header.setPoNo(hdr.getPoNo());
            header.setMaNo(hdr.getMaNo());
            header.setMaType(hdr.getMaType());
            header.setVendorCode(hdr.getVendorCode());
            header.setSubject(hdr.getSubject());
            header.setRefNo(hdr.getRefNo());
            header.setRemarks(hdr.getRemarks());
            header.setMaSignOff(hdr.getMaSignOff());
            header.setRequestId(hdr.getRequestId());
            header.setAuthSeq(hdr.getAuthSeq());
            header.setAuthSeqFin(hdr.getAuthSeqFin());
            header.setCurUser(hdr.getCurUser());
            header.setCurUserInd(hdr.getCurUserInd());
            header.setSignId(hdr.getSignId());
            header.setReqId(hdr.getReqId());
            header.setFinStatus(hdr.getFinStatus());
            header.setRecInd(hdr.getRecInd());
            header.setFlag(hdr.getFlag());
            header.setStatus(hdr.getStatus());
            header.setPurDiv(hdr.getPurDiv());
            header.setPurSec(hdr.getPurSec());
            header.setOldPoValue(hdr.getOldPoValue());
            header.setNewPoValue(hdr.getNewPoValue());
            header.setPoMaSrNo(hdr.getPoMaSrNo());
            header.setPublishFlag(hdr.getPublishFlag());
            header.setSent4Vet(hdr.getSent4Vet());
            header.setVetBy(hdr.getVetBy());
            header.setReqFlag(hdr.getReqFlag());

            if (hdr.getMaDate() != null && !hdr.getMaDate().isBlank()) {
                try { header.setMaDate(VendorPoServiceImpl.parseDateFromMaValue(hdr.getMaDate())); } catch (Exception ignored) {}
            }

            if (hdr.getRefDate() != null && !hdr.getRefDate().isBlank()) {
                try { header.setRefDate(VendorPoServiceImpl.parseDateFromMaValue(hdr.getRefDate())); } catch (Exception ignored) {}
            }

            if (hdr.getMaKeyDate() != null && !hdr.getMaKeyDate().isBlank()) {
                try { header.setMaKeyDate(VendorPoServiceImpl.parseDateFromMaValue(hdr.getMaKeyDate())); } catch (Exception ignored) {}
            }

            if (hdr.getVetDate() != null && !hdr.getVetDate().isBlank()) {
                try { header.setVetDate(VendorPoServiceImpl.parseDateFromMaValue(hdr.getVetDate())); } catch (Exception ignored) {}
            }
        }

        // Fallback for poKey, poNo, rly, maNo, maDate if missing in header DTO
        if (request != null) {
            if (header.getMaNo() == null || header.getMaNo().isBlank()) {
                if (request.getMaNo() != null && !request.getMaNo().isBlank()) header.setMaNo(request.getMaNo());
                else if (request.getData() != null && request.getData().getMaNo() != null && !request.getData().getMaNo().isBlank()) header.setMaNo(request.getData().getMaNo());
            }

            if (header.getMaDate() == null) {
                String rawMaDate = request.getMaDate() != null && !request.getMaDate().isBlank() ? request.getMaDate() : (request.getData() != null ? request.getData().getMaDate() : null);
                if (rawMaDate != null && !rawMaDate.isBlank()) {
                    try { header.setMaDate(VendorPoServiceImpl.parseDateFromMaValue(rawMaDate)); } catch (Exception ignored) {}
                }
            }

            if (header.getPoNo() == null || header.getPoNo().isBlank()) {
                if (request.getPoNo() != null && !request.getPoNo().isBlank()) header.setPoNo(request.getPoNo());
            }

            if (header.getPoKey() == null || header.getPoKey().isBlank()) {
                if (request.getPoKey() != null && !request.getPoKey().isBlank()) header.setPoKey(request.getPoKey());
            }

            if (header.getRly() == null || header.getRly().isBlank()) {
                if (request.getRly() != null && !request.getRly().isBlank()) header.setRly(request.getRly());
            }

            if (header.getVendorCode() == null || header.getVendorCode().isBlank()) {
                if (request.getVendorCode() != null && !request.getVendorCode().isBlank()) header.setVendorCode(request.getVendorCode());
            }

            if (request.getData() != null) {
                if ((header.getPoKey() == null || header.getPoKey().isBlank()) && request.getData().getPoHdr() != null) {
                    if (request.getData().getPoHdr().getPoKey() != null) header.setPoKey(request.getData().getPoHdr().getPoKey());
                    if (request.getData().getPoHdr().getPoNo() != null) header.setPoNo(request.getData().getPoHdr().getPoNo());
                }
                if ((header.getPoKey() == null || header.getPoKey().isBlank()) && request.getData().getPoDtl() != null && !request.getData().getPoDtl().isEmpty()) {
                    AmendedPoItemDTO firstItem = request.getData().getPoDtl().get(0);
                    if (firstItem.getPoKey() != null && !firstItem.getPoKey().isBlank()) header.setPoKey(firstItem.getPoKey());
                    if (firstItem.getPoNo() != null && !firstItem.getPoNo().isBlank()) header.setPoNo(firstItem.getPoNo());
                    if (header.getRly() == null) header.setRly(firstItem.getRly());
                }
                if ((header.getPoNo() == null || header.getPoNo().isBlank()) && request.getData().getMmpPomaDtl() != null && !request.getData().getMmpPomaDtl().isEmpty()) {
                    MaPoItemDTO firstMaItem = request.getData().getMmpPomaDtl().get(0);
                    if (firstMaItem.getRefPoNo() != null && !firstMaItem.getRefPoNo().isBlank()) header.setPoNo(firstMaItem.getRefPoNo());
                    if (header.getRly() == null) header.setRly(firstMaItem.getRly());
                }
            }
        }

        // Fill remaining missing header fields from original PoHeader in DB if available
        try {
            PoHeader origPo = findPoHeaderByPoKeyOrPoNo(header.getPoKey(), header.getPoNo());
            if (origPo != null) {
                if (header.getPoKey() == null) header.setPoKey(origPo.getPoKey());
                if (header.getPoNo() == null) header.setPoNo(origPo.getPoNo());
                if (header.getRly() == null) header.setRly(origPo.getRlyCd());
                if (header.getVendorCode() == null) header.setVendorCode(origPo.getVendorCode());

                if (header.getMaKey() == null) header.setMaKey(origPo.getPoKey() != null ? origPo.getPoKey() : header.getPoKey());
                if (header.getMaKeyDate() == null) header.setMaKeyDate(header.getMaDate() != null ? header.getMaDate() : LocalDate.now());
                if (header.getMaNo() == null) {
                    int count = origPo.getAmendmentCount() != null ? origPo.getAmendmentCount() + 1 : 1;
                    header.setMaNo(String.format("%03d", count));
                }
                if (header.getMaDate() == null) header.setMaDate(LocalDate.now());
                if (header.getSubject() == null) header.setSubject("Amendment to P.O.No. " + origPo.getPoNo());
                if (header.getRefNo() == null) header.setRefNo("AN/" + LocalDate.now().getYear() + "/" + (origPo.getRlyShortName() != null ? origPo.getRlyShortName() : "RLY"));
                if (header.getRefDate() == null) header.setRefDate(header.getMaDate() != null ? header.getMaDate() : LocalDate.now());
                if (header.getStatus() == null) header.setStatus("A");
                if (header.getPoMaSrNo() == null) header.setPoMaSrNo("001");
            }
        } catch (Exception ignored) {}

        return poMaHeaderRepository.save(header);
    }

    private void saveMaDetails(
            PoMaHeader header,
            List<MaPoItemDTO> dtos,
            List<AmendedPoItemDTO> fallbackDtos) {

        List<PoMaDetail> items = new ArrayList<>();

        if (dtos != null && !dtos.isEmpty()) {
            for (MaPoItemDTO dto : dtos) {
                PoMaDetail item = new PoMaDetail();
                item.setMaPoHeader(header);
                item.setRly(dto.getRly() != null ? dto.getRly() : header.getRly());
                item.setMaKey(dto.getMaKey() != null ? dto.getMaKey() : header.getMaKey());
                item.setSlNo(dto.getSlNo());
                item.setMaFld(dto.getMaFld());
                item.setMaFldDescr(dto.getMaFldDescr());
                item.setOldValue(dto.getOldValue());
                item.setNewValue(dto.getNewValue());
                item.setNewValueInd(dto.getNewValueInd());
                item.setNewValueFlag(dto.getNewValueFlag());
                item.setPlNo(dto.getPlNo());
                item.setPoSr(dto.getPoSr());
                item.setExpSr(dto.getExpSr());
                item.setExpCode(dto.getExpCode());
                item.setCondSlNo(dto.getCondSlNo());
                item.setCondNo(dto.getCondNo());
                item.setCondCode(dto.getCondCode());
                item.setStatus(dto.getStatus());
                item.setMaSrNo(dto.getMaSrNo());
                item.setOrigDp(dto.getOrigDp());
                item.setPaymentYear(dto.getPaymentYear());
                item.setNewPoSrData(dto.getNewPoSrData());
                item.setRefPoNo(dto.getRefPoNo() != null ? dto.getRefPoNo() : header.getPoNo());
                item.setConsigneeRly(dto.getConsigneeRly());
                items.add(item);
            }
        } else if (fallbackDtos != null && !fallbackDtos.isEmpty()) {
            int seq = 1;
            for (AmendedPoItemDTO dto : fallbackDtos) {
                PoMaDetail item = new PoMaDetail();
                item.setMaPoHeader(header);
                item.setRly(dto.getRly() != null ? dto.getRly() : header.getRly());
                item.setMaKey(header.getMaKey());
                item.setSlNo(String.valueOf(seq++));
                item.setPlNo(dto.getPlNo());
                item.setPoSr(dto.getItemSrNo());
                item.setRefPoNo(header.getPoNo() != null ? header.getPoNo() : dto.getPoNo());
                item.setConsigneeRly(dto.getConsigneeRly());

                if (dto.getDeliveryDate() != null) {
                    item.setOrigDp(dto.getDeliveryDate());
                    item.setOldValue(dto.getDeliveryDate());
                }
                if (dto.getExtendedDeliveryDate() != null) {
                    item.setNewValue(dto.getExtendedDeliveryDate());
                    item.setMaFld("DP");
                    item.setMaFldDescr("Delivery Period End");
                } else if (dto.getDeliveryDate() != null) {
                    item.setNewValue(dto.getDeliveryDate());
                    item.setMaFld("DP");
                    item.setMaFldDescr("Delivery Period End");
                }
                items.add(item);
            }
        }

        if (!items.isEmpty()) {
            if (header.getItems() == null) {
                header.setItems(new ArrayList<>());
            } else {
                header.getItems().clear();
            }
            header.getItems().addAll(items);
            poMaDetailRepository.saveAll(items);
        }
    }

    private AmendedPoHeader saveAmendedPoHeader(List<AmendedPoItemDTO> items, AmendedPoHeaderDTO poHdrDto) {

        if (items == null || items.isEmpty()) {
            return null;
        }

        String itemPoKey = items.get(0).getPoKey();
        String itemPoNo = items.get(0).getPoNo();

        // FIND ORIGINAL PO HEADER
        PoHeader poHeader = findPoHeaderByPoKeyOrPoNo(itemPoKey, itemPoNo);

        AmendedPoHeader entity = new AmendedPoHeader();

        // ===================================
        // COPY FROM ORIGINAL PO HEADER IF PRESENT
        // ===================================

        if (poHeader != null) {
            entity.setPoKey(poHeader.getPoKey());
            entity.setPoNo(poHeader.getPoNo());
            entity.setL5PoNo(poHeader.getL5PoNo());
            entity.setRlyCd(poHeader.getRlyCd());
            entity.setRlyShortName(poHeader.getRlyShortName());
            entity.setPurchaserCode(poHeader.getPurchaserCode());
            entity.setPurchaserDetail(poHeader.getPurchaserDetail());
            entity.setStockNonStock(poHeader.getStockNonStock());
            entity.setRlyNonRly(poHeader.getRlyNonRly());
            entity.setPoOrLetter(poHeader.getPoOrLetter());
            entity.setVendorCode(poHeader.getVendorCode());
            entity.setVendorDetails(poHeader.getVendorDetails());
            entity.setFirmDetails(poHeader.getFirmDetails());
            entity.setInspectingAgency(poHeader.getInspectingAgency());
            entity.setPoStatus(poHeader.getPoStatus());
            entity.setPdfPath(poHeader.getPdfPath());
            entity.setPoDate(poHeader.getPoDate());
            entity.setReceivedDate(poHeader.getReceivedDate());
            entity.setCrisTimestamp(poHeader.getCrisTimestamp());
            entity.setUserId(poHeader.getUserId());
            entity.setSourceSystem(poHeader.getSourceSystem() != null ? poHeader.getSourceSystem() : "CRIS_AMEND");
            entity.setRegionCode(poHeader.getRegionCode());
            entity.setRemarks(poHeader.getRemarks());
            entity.setBillPayOff(poHeader.getBillPayOff());
            entity.setBillPayOffName(poHeader.getBillPayOffName());
            entity.setPoiCd(poHeader.getPoiCd());
            entity.setItemCat(poHeader.getItemCat());
            entity.setItemCatDescr(poHeader.getItemCatDescr());
            entity.setCaseNo(poHeader.getCaseNo());
            entity.setCaseStatus(poHeader.getCaseStatus());
        } else {
            entity.setPoKey(itemPoKey);
            entity.setPoNo(itemPoNo);
            if (!items.isEmpty()) {
                entity.setRlyCd(items.get(0).getRly());
                entity.setBillPayOff(items.get(0).getBillPayOff());
                entity.setBillPayOffName(items.get(0).getBillPayOffDesc());
            }
            entity.setSourceSystem("CRIS_AMEND");
        }

        // Overlay with poHdrDto if present
        if (poHdrDto != null) {
            if (poHdrDto.getPoKey() != null && !poHdrDto.getPoKey().isBlank()) entity.setPoKey(poHdrDto.getPoKey());
            if (poHdrDto.getPoNo() != null && !poHdrDto.getPoNo().isBlank()) entity.setPoNo(poHdrDto.getPoNo());
            if (poHdrDto.getRlyCd() != null && !poHdrDto.getRlyCd().isBlank()) entity.setRlyCd(poHdrDto.getRlyCd());
            if (poHdrDto.getVendorCode() != null && !poHdrDto.getVendorCode().isBlank()) entity.setVendorCode(poHdrDto.getVendorCode());
            if (poHdrDto.getInspectingAgency() != null && !poHdrDto.getInspectingAgency().isBlank()) entity.setInspectingAgency(poHdrDto.getInspectingAgency());
            if (poHdrDto.getPoStatus() != null && !poHdrDto.getPoStatus().isBlank()) entity.setPoStatus(poHdrDto.getPoStatus());
            if (poHdrDto.getBillPayOff() != null && !poHdrDto.getBillPayOff().isBlank()) entity.setBillPayOff(poHdrDto.getBillPayOff());
            if (poHdrDto.getPoDate() != null && !poHdrDto.getPoDate().isBlank()) entity.setPoDate(parseFlexibleDateTime(poHdrDto.getPoDate()));
            if (poHdrDto.getCrisTimestamp() != null && !poHdrDto.getCrisTimestamp().isBlank()) entity.setCrisTimestamp(parseFlexibleDateTime(poHdrDto.getCrisTimestamp()));
        }

        return amendmentPoHeaderRepository.save(entity);
    }

    private void saveAmendedPoItems(
            AmendedPoHeader header,
            List<AmendedPoItemDTO> dtos) {

        List<AmendedPoItem> items = new ArrayList<>();

        for (AmendedPoItemDTO dto : dtos) {

            AmendedPoItem item = new AmendedPoItem();

            item.setAmendedPoHeader(header);

            // BASIC
            item.setRly(dto.getRly() != null ? dto.getRly() : header.getRlyCd());
            item.setItemSrNo(dto.getItemSrNo());
            item.setPoKey(dto.getPoKey() != null ? dto.getPoKey() : header.getPoKey());
            item.setCaseNo(dto.getPoKey() != null ? dto.getPoKey() : header.getCaseNo());
            item.setPlNo(dto.getPlNo());
            item.setItemDesc(dto.getItemDesc());

            // CONSIGNEE
            item.setConsigneeCd(dto.getConsigneeCd());
            item.setImmsConsigneeCd(dto.getImmsConsigneeCd());
            item.setImmsConsigneeName(dto.getImmsConsigneeName());
            item.setConsigneeDetail(dto.getConsigneeDetail());
            item.setConsigneeRly(dto.getConsigneeRly());
            item.setConsigneeRlyShortName(dto.getConsigneeRlyShortName());
            item.setPRly(dto.getPRly());

            // BILLING
            item.setBillPayOff(dto.getBillPayOff() != null ? dto.getBillPayOff() : header.getBillPayOff());
            item.setBillPayOffDesc(dto.getBillPayOffDesc());
            item.setBillPassOff(dto.getBillPassOff());

            // UOM
            item.setUomCd(dto.getUomCd());
            item.setUom(dto.getUom());

            // OTHER
            item.setAllocation(dto.getAllocation());
            item.setUserId(dto.getUserId());
            item.setSourceSystem("CRIS_AMEND");

            // QUANTITY
            item.setQty(parseInteger(dto.getQty()));
            item.setQtyCancelled(parseInteger(dto.getQtyCancelled()));

            // FINANCIAL
            item.setRate(bd(dto.getRate()));
            item.setBasicValue(bd(dto.getBasicValue()));
            item.setSalesTaxPercent(bd(dto.getSalesTaxPercent()));
            item.setSalesTax(bd(dto.getSalesTax()));
            item.setDiscountType(dto.getDiscountType());
            item.setDiscountPercent(bd(dto.getDiscountPercent()));
            item.setDiscount(bd(dto.getDiscount()));
            item.setValue(bd(dto.getValue()));
            item.setOtChargeType(dto.getOtChargeType());
            item.setOtChargePercent(bd(dto.getOtChargePercent()));
            item.setOtherCharges(bd(dto.getOtherCharges()));

            // DATES
            if (dto.getDeliveryDate() != null && !dto.getDeliveryDate().isBlank()) {
                item.setDeliveryDate(parseFlexibleDeliveryDateTime(dto.getDeliveryDate()));
            }

            if (dto.getExtendedDeliveryDate() != null && !dto.getExtendedDeliveryDate().isBlank()) {
                item.setExtendedDeliveryDate(parseFlexibleDeliveryDateTime(dto.getExtendedDeliveryDate()));
            }

            if (dto.getCrisTimestamp() != null && !dto.getCrisTimestamp().isBlank()) {
                item.setCrisTimestamp(parseFlexibleDateTime(dto.getCrisTimestamp()));
            }

            items.add(item);
        }

        if (header.getItems() == null) {
            header.setItems(new ArrayList<>());
        }
        header.getItems().addAll(items);

        amendmentPoItemRepository.saveAll(items);
    }

    private void syncPoHeader(
            AmendedPoHeader amendedHeader) {

        if (amendedHeader == null) return;

        PoHeader poHeader = findPoHeaderByPoKeyOrPoNo(
                amendedHeader.getPoKey(), amendedHeader.getPoNo());

        if (poHeader == null) return;

        if (amendedHeader.getPoNo() != null) poHeader.setPoNo(amendedHeader.getPoNo());
        if (amendedHeader.getRlyCd() != null) poHeader.setRlyCd(amendedHeader.getRlyCd());
        if (amendedHeader.getVendorCode() != null) poHeader.setVendorCode(amendedHeader.getVendorCode());
        if (amendedHeader.getInspectingAgency() != null) poHeader.setInspectingAgency(amendedHeader.getInspectingAgency());
        if (amendedHeader.getPoStatus() != null) poHeader.setPoStatus(amendedHeader.getPoStatus());
        if (amendedHeader.getBillPayOff() != null) poHeader.setBillPayOff(amendedHeader.getBillPayOff());
        if (amendedHeader.getRegionCode() != null) poHeader.setRegionCode(amendedHeader.getRegionCode());
        if (amendedHeader.getPoDate() != null) poHeader.setPoDate(amendedHeader.getPoDate());

        headerRepo.save(
                poHeader);
    }

    private void syncPoItems(
            AmendedPoHeader amendedHeader) {
        syncPoItems(amendedHeader, null);
    }

    // exactQtyBySr: quantities as received, keyed by item sr no; overrides the whole-number staging qty
    private void syncPoItems(
            AmendedPoHeader amendedHeader,
            Map<String, BigDecimal> exactQtyBySr) {

        if (amendedHeader == null) return;

        PoHeader poHeader = findPoHeaderByPoKeyOrPoNo(
                amendedHeader.getPoKey(), amendedHeader.getPoNo());

        if (poHeader == null) return;

        List<AmendedPoItem> amendedItems = amendmentPoItemRepository
                .findByAmendedPoHeader(
                        amendedHeader);

        Map<String, PoItem> existingItems = itemRepo
                .findByPoHeader(poHeader)
                .stream()
                .filter(item -> item.getItemSrNo() != null && !item.getItemSrNo().isBlank())
                .collect(Collectors.toMap(
                        PoItem::getItemSrNo,
                        Function.identity(),
                        (existing, replacement) -> existing));

        for (AmendedPoItem amendedItem : amendedItems) {
            if (amendedItem.getItemSrNo() == null || amendedItem.getItemSrNo().isBlank() || amendedItem.getItemSrNo().contains("*")) {
                continue; // Skip items without a valid serial number or wildcard
            }

            PoItem poItem = existingItems.get(amendedItem.getItemSrNo());

            if (poItem == null) {
                poItem = new PoItem();
                poItem.setPoHeader(poHeader);
                poItem.setItemSrNo(amendedItem.getItemSrNo());
            }

            copyAmendedItemToPo(amendedItem, poItem);
            if (exactQtyBySr != null) {
                BigDecimal exact = exactQtyBySr.get(amendedItem.getItemSrNo().trim());
                if (exact != null) poItem.setQtyExact(exact);
            }
            itemRepo.save(poItem);
        }
    }

    /*
     * private void copyAmendedItemToPo(
     * AmendedPoItem source,
     * PoItem target) {
     * 
     * 
     * 
     * if (source.getRly() != null)
     * target.setRly(source.getRly());
     * 
     * if (source.getPlNo() != null)
     * target.setPlNo(source.getPlNo());
     * 
     * if (source.getQty() != null)
     * target.setQty(source.getQty());
     * 
     * if (source.getRate() != null)
     * target.setRate(source.getRate());
     * 
     * if (source.getAllocation() != null)
     * target.setAllocation(source.getAllocation());
     * 
     * if (source.getBillPayOff() != null)
     * target.setBillPayOff(source.getBillPayOff());
     * 
     * if (source.getBillPassOff() != null)
     * target.setBillPassOff(source.getBillPassOff());
     * 
     * if (source.getConsigneeRly() != null)
     * target.setConsigneeRly(source.getConsigneeRly());
     * 
     * if (source.getPRly() != null)
     * target.setPRly(source.getPRly());
     * 
     * if (source.getExtendedDeliveryDate() != null)
     * target.setExtendedDeliveryDate(
     * source.getExtendedDeliveryDate());
     * 
     * if (source.getCrisTimestamp() != null)
     * target.setCrisTimestamp(
     * source.getCrisTimestamp());
     * }
     */
    private void copyAmendedItemToPo(
            AmendedPoItem source,
            PoItem target) {

        // =========================
        // BASIC
        // =========================

        if (source.getRly() != null)
            target.setRly(source.getRly());

        if (source.getCaseNo() != null)
            target.setCaseNo(source.getCaseNo());

        if (source.getItemSrNo() != null)
            target.setItemSrNo(source.getItemSrNo());

        if (source.getPlNo() != null)
            target.setPlNo(source.getPlNo());

        if (source.getItemDesc() != null)
            target.setItemDesc(source.getItemDesc());

        // =========================
        // CONSIGNEE
        // =========================

        if (source.getConsigneeCd() != null)
            target.setConsigneeCd(source.getConsigneeCd());

        if (source.getImmsConsigneeCd() != null)
            target.setImmsConsigneeCd(source.getImmsConsigneeCd());

        if (source.getImmsConsigneeName() != null)
            target.setImmsConsigneeName(source.getImmsConsigneeName());

        if (source.getConsigneeDetail() != null)
            target.setConsigneeDetail(source.getConsigneeDetail());

        if (source.getConsigneeRly() != null)
            target.setConsigneeRly(source.getConsigneeRly());

        if (source.getConsigneeRlyShortName() != null)
            target.setConsigneeRlyShortName(
                    source.getConsigneeRlyShortName());

        // =========================
        // QTY & UOM
        // =========================

        if (source.getQty() != null)
            target.setQty(source.getQty());

        if (source.getQtyCancelled() != null)
            target.setQtyCancelled(source.getQtyCancelled());

        if (source.getUomCd() != null)
            target.setUomCd(source.getUomCd());

        if (source.getUom() != null)
            target.setUom(source.getUom());

        // =========================
        // FINANCIALS
        // =========================

        if (source.getRate() != null)
            target.setRate(source.getRate());

        if (source.getBasicValue() != null)
            target.setBasicValue(source.getBasicValue());

        if (source.getSalesTaxPercent() != null)
            target.setSalesTaxPercent(
                    source.getSalesTaxPercent());

        if (source.getSalesTax() != null)
            target.setSalesTax(source.getSalesTax());

        if (source.getDiscountType() != null)
            target.setDiscountType(
                    source.getDiscountType());

        if (source.getDiscountPercent() != null)
            target.setDiscountPercent(
                    source.getDiscountPercent());

        if (source.getDiscount() != null)
            target.setDiscount(source.getDiscount());

        if (source.getValue() != null)
            target.setValue(source.getValue());

        if (source.getOtChargeType() != null)
            target.setOtChargeType(
                    source.getOtChargeType());

        if (source.getOtChargePercent() != null)
            target.setOtChargePercent(
                    source.getOtChargePercent());

        if (source.getOtherCharges() != null)
            target.setOtherCharges(
                    source.getOtherCharges());

        // =========================
        // DATES
        // =========================

        if (source.getDeliveryDate() != null)
            target.setDeliveryDate(
                    source.getDeliveryDate());

        if (source.getExtendedDeliveryDate() != null)
            target.setExtendedDeliveryDate(
                    source.getExtendedDeliveryDate());

        if (source.getCrisTimestamp() != null)
            target.setCrisTimestamp(
                    source.getCrisTimestamp());

        // =========================
        // MISC
        // =========================

        if (source.getAllocation() != null)
            target.setAllocation(source.getAllocation());

        if (source.getUserId() != null)
            target.setUserId(source.getUserId());

        if (source.getSourceSystem() != null)
            target.setSourceSystem(
                    source.getSourceSystem());

        if (source.getPRly() != null)
            target.setPRly(source.getPRly());

        if (source.getBillPayOff() != null)
            target.setBillPayOff(
                    source.getBillPayOff());

        if (source.getBillPayOffDesc() != null)
            target.setBillPayOffDesc(
                    source.getBillPayOffDesc());

        if (source.getBillPassOff() != null)
            target.setBillPassOff(
                    source.getBillPassOff());
    }

    /*
     * 
     * private void copyAmendedHeaderToPo(
     * AmendedPoHeader source,
     * PoHeader target) {
     * 
     * if (source.getPoNo() != null) {
     * target.setPoNo(source.getPoNo());
     * }
     * 
     * if (source.getRlyCd() != null) {
     * target.setRlyCd(source.getRlyCd());
     * }
     * 
     * if (source.getVendorCode() != null) {
     * target.setVendorCode(source.getVendorCode());
     * }
     * 
     * if (source.getInspectingAgency() != null) {
     * target.setInspectingAgency(
     * source.getInspectingAgency());
     * }
     * 
     * if (source.getPoStatus() != null) {
     * target.setPoStatus(
     * source.getPoStatus());
     * }
     * 
     * if (source.getBillPayOff() != null) {
     * target.setBillPayOff(
     * source.getBillPayOff());
     * }
     * 
     * if (source.getPoDate() != null) {
     * target.setPoDate(
     * source.getPoDate());
     * }
     * 
     * if (source.getCrisTimestamp() != null) {
     * target.setCrisTimestamp(
     * source.getCrisTimestamp());
     * }
     * }
     */
    private void copyAmendedHeaderToPo(
            AmendedPoHeader source,
            PoHeader target) {

        if (source.getPoNo() != null)
            target.setPoNo(source.getPoNo());

        if (source.getRlyCd() != null)
            target.setRlyCd(source.getRlyCd());

        if (source.getVendorCode() != null)
            target.setVendorCode(source.getVendorCode());

        if (source.getInspectingAgency() != null)
            target.setInspectingAgency(
                    source.getInspectingAgency());

        if (source.getPoStatus() != null)
            target.setPoStatus(
                    source.getPoStatus());

        if (source.getBillPayOff() != null)
            target.setBillPayOff(
                    source.getBillPayOff());

        if (source.getRegionCode() != null)
            target.setRegionCode(
                    source.getRegionCode());

        if (source.getPoDate() != null)
            target.setPoDate(
                    source.getPoDate());

        if (source.getCrisTimestamp() != null)
            target.setCrisTimestamp(
                    source.getCrisTimestamp());
    }

    @Transactional
    public void savePoCancellationFromFrontend(PoCancellationRequestDto request) {

        PoCancellationHeaderDto hdr = request.getHeader();
        List<PoCancellationDetailDto> dtls = request.getDetails();

        if (hdr == null)
            throw new RuntimeException("Header missing");
        if (dtls == null || dtls.isEmpty())
            throw new RuntimeException("Details missing");

        String caKey = hdr.getCakey();
        if (caKey == null || caKey.isBlank())
            throw new RuntimeException("CAKEY is mandatory");

        if (statusRepo.existsByRefTypeAndRefKey("PO_CA", caKey)) {
            throw new RuntimeException("Already processed");
        }

        CrisSyncStatus status = new CrisSyncStatus();
        status.setRefType("PO_CA");
        status.setRefKey(caKey);
        status.setRly(hdr.getRly());
        status.setStatus("FETCHED");
        status.setFetchedAt(LocalDateTime.now());

        statusRepo.save(status);

        try {

            if (poCancellationHeaderRepo.existsByCakey(caKey)) {
                throw new RuntimeException("Already exists in DB");
            }

            PoCancellationHeader h = new PoCancellationHeader();

            h.setCakey(caKey);
            h.setRly(hdr.getRly());
            h.setPokey(hdr.getPokey());
            h.setPoNo(hdr.getPoNo());
            h.setCaNo(hdr.getCaNo());
            h.setCaType(hdr.getCaType());
            h.setVcode(hdr.getVcode());

            h.setRefNo(hdr.getRefNo());
            h.setRemarks(hdr.getRemarks());
            h.setCaSignOff(hdr.getCaSignOff());
            h.setStatus(hdr.getStatus());

            h.setPurDiv(hdr.getPurDiv());
            h.setPurSec(hdr.getPurSec());

            h.setRequestId(hdr.getRequestId());
            h.setAuthSeq(hdr.getAuthSeq());
            h.setAuthSeqFin(hdr.getAuthSeqFin());

            h.setCuruser(hdr.getCuruser());
            h.setCuruserInd(hdr.getCuruserInd());

            h.setSignId(hdr.getSignId());
            h.setReqId(hdr.getReqId());

            h.setFinStatus(hdr.getFinStatus());
            h.setRecInd(hdr.getRecInd());
            h.setFlag(hdr.getFlag());

            h.setRecadvNo(hdr.getRecadvNo());
            h.setPoMaSrno(hdr.getPoMaSrno());
            h.setCaReason(hdr.getCaReason());

            h.setPublishFlag(hdr.getPublishFlag());
            h.setVetBy(hdr.getVetBy());

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

            if (hdr.getCakeyDate() != null && !hdr.getCakeyDate().isBlank())
                h.setCakeyDate(LocalDate.parse(hdr.getCakeyDate(), formatter));

            if (hdr.getCaDate() != null && !hdr.getCaDate().isBlank())
                h.setCaDate(LocalDate.parse(hdr.getCaDate(), formatter));

            if (hdr.getRefDate() != null && !hdr.getRefDate().isBlank())
                h.setRefDate(LocalDate.parse(hdr.getRefDate(), formatter));

            if (hdr.getReinstDate() != null && !hdr.getReinstDate().isBlank())
                h.setReinstDate(LocalDate.parse(hdr.getReinstDate(), formatter));

            if (hdr.getVetDate() != null && !hdr.getVetDate().isBlank())
                h.setVetDate(LocalDate.parse(hdr.getVetDate(), formatter));

            if (hdr.getOldPoValue() != null && !hdr.getOldPoValue().isBlank())
                h.setOldPoValue(new BigDecimal(hdr.getOldPoValue()));

            if (hdr.getNewPoValue() != null && !hdr.getNewPoValue().isBlank())
                h.setNewPoValue(new BigDecimal(hdr.getNewPoValue()));

            if (hdr.getRecoveryAmt() != null && !hdr.getRecoveryAmt().isBlank())
                h.setRecoveryAmt(new BigDecimal(hdr.getRecoveryAmt()));

            poCancellationHeaderRepo.save(h);

            List<PoCancellationDetail> detailList = new ArrayList<>();

            for (PoCancellationDetailDto d : dtls) {

                PoCancellationDetail entity = new PoCancellationDetail();

                entity.setHeader(h);
                entity.setRly(d.getRly());
                entity.setCakey(d.getCakey());
                entity.setSlno(d.getSlno());
                entity.setPlNo(d.getPlNo());
                entity.setPoSr(d.getPoSr());
                entity.setStatus(d.getStatus());
                entity.setDemStatus(d.getDemStatus());

                if (d.getPoBalQty() != null && !d.getPoBalQty().isBlank())
                    entity.setPoBalQty(new BigDecimal(d.getPoBalQty()));

                if (d.getCancQty() != null && !d.getCancQty().isBlank())
                    entity.setCancQty(new BigDecimal(d.getCancQty()));

                detailList.add(entity);
            }

            poCancellationDetailRepo.saveAll(detailList);

            status.setStatus("SAVED");
            status.setProcessedAt(LocalDateTime.now());
            statusRepo.save(status);

        } catch (Exception e) {

            status.setStatus("FAILED");
            status.setErrorMessage(e.getMessage());
            statusRepo.save(status);

            throw e;
        }
    }

    @Override
    public String getImmsToken() {
        return authService.getToken();
    }

    @Override
    public String getPoDateByPoNo(String poNo) {
        PoHeader header = headerRepo.findByPoNo(poNo)
                .orElseThrow(() -> new RuntimeException("PO not found in database for PO No: " + poNo));
        if (header.getPoDate() != null) {
            // MySQL JDBC with serverTimezone=UTC converts the stored UTC datetime to
            // the JVM's local timezone (IST +05:30) before mapping to LocalDateTime.
            // e.g. DB: 2025-10-15 19:19:00 UTC → JVM reads as 2025-10-16 00:49:00 IST
            // So we must re-attach the system timezone and convert back to UTC
            // to recover the original calendar date (15/10/2025, not 16/10/2025).
            java.time.LocalDate originalDate = header.getPoDate()
                    .atZone(java.time.ZoneId.systemDefault())           // treat as IST
                    .withZoneSameInstant(java.time.ZoneOffset.UTC)      // convert to UTC
                    .toLocalDate();                                      // 2025-10-15
            return originalDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }
        return null;
    }

    @Override
    public PoHeader getPoHeaderByPoNo(String poNo) {
        return headerRepo.findByPoNo(poNo).orElse(null);
    }

    @Override
    public Object fetchPoData(java.util.Map<String, String> requestValues) {
        String token = getImmsToken();

        String urlEnding = "/purchase/getPOData";
        java.util.Map<String, String> payload = new java.util.HashMap<>(requestValues);

        if (payload.containsKey("maNo") && payload.get("maNo") != null && !payload.get("maNo").isBlank()) {
            urlEnding = "/purchase/getPoMaData";
            payload.remove("amended");
        } else if (payload.containsKey("caNo") && payload.get("caNo") != null && !payload.get("caNo").isBlank()) {
            urlEnding = "/purchase/getPoCaData";
            payload.remove("amended");
        } else if (payload.containsKey("amended")) {
            urlEnding = "/purchase/getAmendedPoData";
            payload.remove("amended");
        }

        String url = crisBaseUrl + urlEnding;
        System.out.println("Calling CRIS API: " + url);
        System.out.println("Payload: " + payload);

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        headers.set("User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");

        org.springframework.http.HttpEntity<java.util.Map<String, String>> entity = new org.springframework.http.HttpEntity<>(
                payload, headers);

        try {
            org.springframework.http.ResponseEntity<Object> response = crisRestTemplate.postForEntity(url, entity,
                    Object.class);
            return response.getBody();
        } catch (Exception e) {
            if ("/purchase/getPOData".equals(urlEnding)) {
                String amendedUrl = crisBaseUrl + "/purchase/getAmendedPoData";
                System.out.println("CRIS getPOData returned error/417, retrying with getAmendedPoData: " + amendedUrl);
                try {
                    org.springframework.http.ResponseEntity<Object> amendedResponse = crisRestTemplate.postForEntity(amendedUrl, entity, Object.class);
                    return amendedResponse.getBody();
                } catch (Exception ex) {
                    System.err.println("Fallback getAmendedPoData also failed: " + ex.getMessage());
                }
            }
            throw new RuntimeException("Error fetching data from CRIS: " + e.getMessage());
        }
    }

}
