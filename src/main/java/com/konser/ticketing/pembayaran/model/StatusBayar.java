package com.konser.ticketing.pembayaran.model;

public enum StatusBayar {
    PENDING("Pending"), SUKSES("Sukses"), GAGAL("Gagal");

    private final String db;

    StatusBayar(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static StatusBayar fromDb(String v) {
        for (StatusBayar s : values()) {
            if (s.db.equals(v)) return s;
        }
        throw new IllegalArgumentException("Status bayar tidak dikenal: " + v);
    }
}
