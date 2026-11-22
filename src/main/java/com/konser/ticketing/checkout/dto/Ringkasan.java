package com.konser.ticketing.checkout.dto;

/** Ringkasan checkout dengan teks yang sudah diformat. */
public record Ringkasan(int idTiket, int idKonser, String namaKonser, String tanggal, String lokasi,
                        String kategori, String hargaSatuan, int jumlah, int sisa,
                        String subtotal, String potongan, String total,
                        String kodePromo, boolean promoDipakai, String pesanPromo) {
}
