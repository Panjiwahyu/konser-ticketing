package com.konser.ticketing.pembayaran.gateway;

/** Instruksi yang ditampilkan ke pelanggan: label (mis. "Nomor Virtual Account") dan isinya. */
public record InstruksiBayar(String label, String isi) {
}
