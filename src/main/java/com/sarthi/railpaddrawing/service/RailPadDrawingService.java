package com.sarthi.railpaddrawing.service;

import com.sarthi.railpaddrawing.dto.RailPadDrawingsDto;

/** Rail Pad drawing masters: pad types, GRSP / CGRSP / NCRGRSP drawings, NCRGRSP catalog parts. */
public interface RailPadDrawingService {

    /** Everything, cached on the server; the Admin write APIs clear the cache. */
    RailPadDrawingsDto getAll();

    /** Drop the cache (call after every add / edit / activate / deactivate). */
    void evictCache();
}
