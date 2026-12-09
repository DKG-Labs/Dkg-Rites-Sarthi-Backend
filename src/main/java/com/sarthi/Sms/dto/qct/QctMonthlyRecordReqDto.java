package com.sarthi.Sms.dto.qct;

import lombok.Data;

/** QCT Record (month-wise): samples declared From–To (dd/MM/yyyy); organisation BSP / JSPL optional (null = all). */
@Data
public class QctMonthlyRecordReqDto {
    private String startDate;
    private String endDate;
    private String organisation;
}
