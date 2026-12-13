package com.konser.ticketing.laporan.dto;

import java.util.List;

/** Laporan penjualan satu periode (semua nilai sudah berupa teks siap tampil, kecuali jumlah). */
public record LaporanTampil(String mulai, String akhir, String konser, List<Baris> baris, int totalPesanan,
                            int totalTiket, String totalPendapatan) {

    public boolean kosong() {
        return baris.isEmpty();
    }

    public record Baris(String konser, String kategori, int pesanan, int tiket, String pendapatan) {
    }
}
