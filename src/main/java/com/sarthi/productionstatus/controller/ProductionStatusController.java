package com.sarthi.productionstatus.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sarthi.productionstatus.dto.ProductionStatusFilterDTO;
import com.sarthi.productionstatus.service.ProductionStatusService;
import com.sarthi.util.APIResponse;
import com.sarthi.util.ResponseBuilder;

import lombok.RequiredArgsConstructor;

/** Railway Board Production Status report (Sleeper / Rail Pad / ERC). Dates yyyy-MM-dd. */
@RestController
@RequestMapping("/api/production-status")
@RequiredArgsConstructor
public class ProductionStatusController {

    private final ProductionStatusService service;

    /** Plant-wise summary for a product and date range (optional railway, product type, drawing no., search). */
    @GetMapping("/summary")
    public APIResponse summary(@RequestParam String product,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               @RequestParam(required = false) List<String> zone,
                               @RequestParam(required = false) List<String> productType,
                               @RequestParam(required = false) List<String> drawingNo,
                               @RequestParam(required = false) String q) {
        return ResponseBuilder.getSuccessResponse(
                service.summary(product, from, to, new ProductionStatusFilterDTO(zone, productType, drawingNo, q)));
    }

    /** One plant: KPIs + date-wise production / acceptance rows (plantKey can contain '/', so it is a query param). */
    @GetMapping("/plant")
    public APIResponse plant(@RequestParam String product,
                             @RequestParam String plantKey,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             @RequestParam(required = false) List<String> zone,
                             @RequestParam(required = false) String entryType,
                             @RequestParam(required = false) List<String> productType,
                             @RequestParam(required = false) List<String> drawingNo,
                             @RequestParam(required = false) String q,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "50") int size) {
        return ResponseBuilder.getSuccessResponse(
                service.plantDetail(product, plantKey, from, to,
                        new ProductionStatusFilterDTO(zone, productType, drawingNo, q), entryType, page, size));
    }
}
