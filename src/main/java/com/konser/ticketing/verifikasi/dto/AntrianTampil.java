package com.konser.ticketing.verifikasi.dto;

/** Satu baris pada daftar Perlu Verifikasi (semua nilai sudah berupa teks siap tampil). */
public record AntrianTampil(int idTransaksi, int idPemesanan, String pelanggan, String konser, String kursi,
                            String total, String alasan, String menungguSejak) {
}
