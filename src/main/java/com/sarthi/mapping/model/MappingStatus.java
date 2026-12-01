package com.sarthi.mapping.model;

/** Status of one register row. */
public enum MappingStatus {
    COMPLETED, PENDING, PARTIAL, CONFLICT;

    public String code() { return name().toLowerCase(); }
}
