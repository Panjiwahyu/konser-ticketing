package com.konser.ticketing.verifikasi.dto;

import java.util.List;

/** Data halaman detail validasi. */
public record RincianVerifikasi(int idTransaksi, int idPemesanan, String pelanggan, String email, String konser,
                                String kursi, int jumlah, String total, String metode, String referensi,
                                String statusTransaksi, String statusPesanan, String alasan, String tanggal,
                                String statusGateway, String kelasGateway, boolean bisaDiputuskan,
                                boolean pesananBatal, List<Keputusan> keputusan) {

    /** Satu keputusan yang pernah diambil pada transaksi ini. */
    public record Keputusan(String admin, String hasil, String catatan, String statusGateway, String waktu) {
    }
}
