package com.konser.ticketing.concert.model;

public enum StatusKonser {
    AKTIF, NONAKTIF;

    public String dbValue() {
        return name().toLowerCase();
    }

    public static StatusKonser fromDb(String v) {
        return StatusKonser.valueOf(v.toUpperCase());
    }
}
