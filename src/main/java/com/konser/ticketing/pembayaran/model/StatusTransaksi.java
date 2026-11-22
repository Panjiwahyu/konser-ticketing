package com.konser.ticketing.pembayaran.model;

public enum StatusTransaksi {
    PENDING("Pending"), PERLU_VERIFIKASI("Perlu Verifikasi"), SUKSES("Sukses"), GAGAL("Gagal");

    private final String db;

    StatusTransaksi(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static StatusTransaksi fromDb(String v) {
        for (StatusTransaksi s : values()) {
            if (s.db.equals(v)) return s;
        }
        throw new IllegalArgumentException("Status transaksi tidak dikenal: " + v);
    }
}
