package com.konser.ticketing.pemesanan.model;

public enum StatusKursi {
    TERSEDIA("Tersedia"), PENDING("Pending"), TERJUAL("Terjual");

    private final String db;

    StatusKursi(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static StatusKursi fromDb(String v) {
        for (StatusKursi s : values()) {
            if (s.db.equals(v)) return s;
        }
        throw new IllegalArgumentException("Status kursi tidak dikenal: " + v);
    }
}
