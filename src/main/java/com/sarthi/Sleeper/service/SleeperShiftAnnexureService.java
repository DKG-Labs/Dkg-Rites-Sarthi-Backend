package com.sarthi.Sleeper.service;

import com.sarthi.Sleeper.dto.ShiftAnnexureDtos.SleeperShiftAnnexureSheetDto;

import java.util.List;

public interface SleeperShiftAnnexureService {

    /**
     * Process annexure sheets of a plant: one per shift date and shift that has records, ordered by date
     * and then by the order of the requested shifts.
     *
     * @param fromDate first shift date, dd/MM/yyyy
     * @param toDate   last shift date, dd/MM/yyyy
     * @param shifts   comma-separated shift codes, for example "A,B,C,General"
     */
    List<SleeperShiftAnnexureSheetDto> getSheets(
            String plantId,
            String vendorCode,
            String fromDate,
            String toDate,
            String shifts);
}
