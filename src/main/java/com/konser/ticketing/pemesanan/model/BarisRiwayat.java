package com.konser.ticketing.pemesanan.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Satu baris riwayat pesanan milik pengguna. statusTransaksi null bila pembayaran belum dimulai. */
public record BarisRiwayat(int idPemesanan, String namaKonser, LocalDateTime tanggalKonser, int jumlah,
                           BigDecimal total, StatusPesanan status, String statusTransaksi,
                           LocalDateTime dibuat) {
}
