package com.sarthi.railpaddrawing.service;

import com.sarthi.railpaddrawing.RailPadDrawingFamily;
import com.sarthi.railpaddrawing.dto.RailPadDrawingSaveRequest;

import java.util.List;
import java.util.Map;

/** Admin / Super Admin changes to the Rail Pad drawing masters, with history. No hard delete. */
public interface RailPadDrawingAdminService {

    /** Add (id null) or edit one row; returns its id. */
    long save(RailPadDrawingFamily family, Long id, RailPadDrawingSaveRequest request);

    void setActive(RailPadDrawingFamily family, long id, boolean active);

    /** Latest changes first; family null = all. */
    List<Map<String, Object>> history(String family, int page, int size);
}
