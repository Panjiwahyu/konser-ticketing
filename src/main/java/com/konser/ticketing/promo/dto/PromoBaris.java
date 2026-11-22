package com.konser.ticketing.promo.dto;

/** Satu baris tabel admin dengan teks yang sudah diformat. */
public record PromoBaris(int id, String kode, String diskon, String periode, String kuota,
                         String status, boolean aktif) {
}
