package com.sarthi.Sleeper.util;

import java.time.LocalDate;

/** One process-annexure sheet: the date the shift started and the shift code as requested. */
public record SleeperShiftKey(LocalDate shiftDate, String shift) {
}
