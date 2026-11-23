package com.konser.ticketing.concert.dto;

import com.konser.ticketing.common.util.Tampilan;

/** Baris daftar konser (sudah diformat untuk tampilan). */
public record KonserItem(int id, String nama, String tanggal, String tanggalPendek, String lokasi, boolean aktif,
                         String hargaMulai, int sisa) {

    public String ilustrasi() { return Tampilan.ilustrasi(id); }

    public String latarKartu() { return Tampilan.latarKartu(id); }

    public String latarArt() { return Tampilan.latarArt(id); }
}
