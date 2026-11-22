package com.konser.ticketing.pembayaran.service;

public enum HasilFinalisasi {
    /** Perubahan akhir diterapkan. */
    DIPROSES,
    /** Sudah final atau sedang menunggu admin: permintaan diabaikan (idempoten). */
    DIABAIKAN,
    /** Dialihkan ke antrean verifikasi admin. */
    PERLU_VERIFIKASI
}
