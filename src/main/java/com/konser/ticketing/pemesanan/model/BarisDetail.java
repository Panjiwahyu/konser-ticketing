package com.konser.ticketing.pemesanan.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Satu kursi pada pesanan, lengkap dengan data konser dan kategorinya (untuk halaman pesanan). */
public record BarisDetail(int idKursi, String nomor, BigDecimal harga, String kategori,
                          String namaKonser, LocalDateTime tanggal, String lokasi,
                          StatusKursi statusKursi, LocalDateTime lockedUntil) {
}
