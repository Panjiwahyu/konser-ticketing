package com.konser.ticketing.pembayaran.model;

public enum SumberFinalisasi {
    GATEWAY("gateway"), ADMIN("admin");

    private final String db;

    SumberFinalisasi(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static SumberFinalisasi fromDb(String v) {
        for (SumberFinalisasi s : values()) {
            if (s.db.equals(v)) return s;
        }
        throw new IllegalArgumentException("Sumber finalisasi tidak dikenal: " + v);
    }
}
