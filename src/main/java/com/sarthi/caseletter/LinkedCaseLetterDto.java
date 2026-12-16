package com.sarthi.caseletter;

import java.time.LocalDateTime;

/**
 * An earlier-stage call (RM / Process) the current call was raised against, with its saved case letter if any.
 * hasCaseLetter = false: the call is still listed so the IE knows its number; fileName / uploadedAt are null.
 */
public record LinkedCaseLetterDto(String stage, String callNo, String icNumber, boolean hasCaseLetter,
                                  String fileName, LocalDateTime uploadedAt) {
    public static final String RAW_MATERIAL = "RAW_MATERIAL";
    public static final String PROCESS = "PROCESS";
}
