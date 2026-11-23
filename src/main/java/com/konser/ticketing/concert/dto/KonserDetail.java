package com.konser.ticketing.concert.dto;

import com.konser.ticketing.common.util.Tampilan;

import java.util.List;

public record KonserDetail(int id, String nama, String tanggal, String tanggalPendek, String lokasi, boolean aktif,
                           List<TiketItem> tiket) {

    public int sisaTotal() { return tiket.stream().mapToInt(TiketItem::sisa).sum(); }

    /** Id kategori pertama yang masih punya kursi; dipilih otomatis di halaman detail. Null bila semua habis. */
    public Integer idTiketPertama() {
        return tiket.stream().filter(t -> t.sisa() > 0).map(TiketItem::id).findFirst().orElse(null);
    }

    public String ilustrasi() { return Tampilan.ilustrasi(id); }

    public String latarArt() { return Tampilan.latarArt(id); }
}
