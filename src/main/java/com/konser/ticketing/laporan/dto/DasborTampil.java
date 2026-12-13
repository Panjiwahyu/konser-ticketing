package com.konser.ticketing.laporan.dto;

import java.util.List;

/** Ringkasan untuk halaman utama admin. Angka penjualan hanya dari transaksi Sukses. */
public record DasborTampil(String namaBulan, String pendapatanBulanIni, int tiketBulanIni, int pesananBulanIni,
                           String pendapatanSemua, int tiketSemua, int pesananSemua,
                           int perluVerifikasi, int menungguPembayaran, List<KonserTeratas> konserTeratas) {

    public record KonserTeratas(String konser, int tiket, String pendapatan) {
    }
}
