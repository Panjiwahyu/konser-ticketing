package com.konser.ticketing.laporan.model;

import java.math.BigDecimal;

/** Penjualan satu kategori tiket pada satu konser, hanya dari transaksi berstatus Sukses. */
public record BarisPenjualan(int idKonser, String namaKonser, String kategori, int jumlahPesanan, int jumlahTiket,
                             BigDecimal pendapatan) {
}
