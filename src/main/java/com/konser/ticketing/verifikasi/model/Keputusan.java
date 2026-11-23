package com.konser.ticketing.verifikasi.model;

public enum Keputusan {
    SETUJU("Setuju"), TOLAK("Tolak");

    private final String db;

    Keputusan(String db) {
        this.db = db;
    }

    public String dbValue() {
        return db;
    }

    public static Keputusan fromDb(String v) {
        for (Keputusan k : values()) {
            if (k.db.equals(v)) return k;
        }
        throw new IllegalArgumentException("Keputusan tidak dikenal: " + v);
    }
}
