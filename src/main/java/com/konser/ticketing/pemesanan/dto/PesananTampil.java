package com.konser.ticketing.pemesanan.dto;

import java.util.List;

/** Halaman pesanan dengan teks yang sudah diformat. */
public record PesananTampil(int id, String status, boolean menunggu, boolean dibatalkan, boolean dibayar,
                            String namaKonser, String tanggal, String lokasi, String kategori,
                            List<String> nomorKursi, String hargaSatuan, int jumlah,
                            String subtotal, String potongan, String total, String batasBayar,
                            boolean bisaBayar, boolean bisaBatal, PembayaranTampil pembayaran,
                            List<TiketTampil> tiket) {

    /** E-ticket yang sudah terbit untuk satu kursi. */
    public record TiketTampil(String kode, String nomorKursi) {
    }

    /** Bagian pembayaran pada halaman pesanan; null bila belum pernah dimulai. */
    public record PembayaranTampil(String metode, String referensi, String labelInstruksi, String isiInstruksi,
                                   String statusTransaksi, String alasan, boolean menungguBayar,
                                   boolean perluVerifikasi, boolean gagal) {
    }
}
