package com.konser.ticketing.pemesanan.model;

public enum StatusPesanan {
    MENUNGGU_PEMBAYARAN("Menunggu Pembayaran"), DIBAYAR("Dibayar"), DIBATALKAN("Dibatalkan");

    private final String db;

    StatusPesanan(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static StatusPesanan fromDb(String v) {
        for (StatusPesanan s : values()) {
            if (s.db.equals(v)) return s;
        }
        throw new IllegalArgumentException("Status pesanan tidak dikenal: " + v);
    }
}
