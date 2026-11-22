package com.konser.ticketing.promo.model;

public enum TipeDiskon {
    PERSEN, NOMINAL;

    public String dbValue() {
        return name().toLowerCase();
    }

    public static TipeDiskon fromDb(String v) {
        return TipeDiskon.valueOf(v.toUpperCase());
    }
}
