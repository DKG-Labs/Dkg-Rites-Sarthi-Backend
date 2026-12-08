package com.sarthi.productionstatus.service;

import java.time.LocalDate;

import com.sarthi.productionstatus.dto.PlantDetailDTO;
import com.sarthi.productionstatus.dto.ProductionStatusFilterDTO;
import com.sarthi.productionstatus.dto.ProductionStatusSummaryDTO;

public interface ProductionStatusService {

    /** Plant-wise produced / accepted (in range) and pending / eligible (production - accepted, 1 April of the FY to the To date). */
    ProductionStatusSummaryDTO summary(String product, LocalDate from, LocalDate to, ProductionStatusFilterDTO filter);

    /** Date-wise production and Final IC rows of one plant with filters, search and paging. */
    PlantDetailDTO plantDetail(String product, String plantKey, LocalDate from, LocalDate to,
                               ProductionStatusFilterDTO filter, String entryType, int page, int size);
}
