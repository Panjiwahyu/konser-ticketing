package com.konser.ticketing.pemesanan.dto;

/** Baris riwayat pesanan yang sudah diformat untuk tampilan. */
public record RiwayatTampil(int id, String konser, String tanggalKonser, int jumlah, String total,
                            String status, String kelasBadge, String pembayaran, String dibuat,
                            boolean punyaTiket) {
}
