package com.konser.ticketing.auth.model;

public enum Role {
    ADMIN, PELANGGAN;

    /** Nilai di kolom user.role (ENUM 'admin','pelanggan'). */
    public String dbValue() {
        return name().toLowerCase();
    }

    public static Role fromDb(String value) {
        return Role.valueOf(value.toUpperCase());
    }
}
