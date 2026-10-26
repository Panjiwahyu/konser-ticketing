package com.konser.ticketing.concert.dto;

/** Baris daftar konser (sudah diformat untuk tampilan). */
public record KonserItem(int id, String nama, String tanggal, String lokasi, boolean aktif, String hargaMulai, int sisa) {
}
