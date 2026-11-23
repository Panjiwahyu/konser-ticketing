package com.konser.ticketing.verifikasi.model;

import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Satu transaksi beserta data pesanan dan pembayarannya, untuk layar validasi admin. */
public record BarisVerifikasi(int idTransaksi, int idPemesanan, String namaPelanggan, String emailPelanggan,
                              String namaKonser, String kursi, int jumlah, BigDecimal total, String metode,
                              String referensi, StatusTransaksi status, String alasan, StatusPesanan statusPesanan,
                              LocalDateTime tanggal) {
}
