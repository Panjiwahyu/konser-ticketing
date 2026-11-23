package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.BarisRiwayat;

import java.util.List;

public interface RiwayatPesananRepository {

    /** Pesanan milik satu pengguna, terbaru lebih dulu (paling banyak {@code batas} baris). */
    List<BarisRiwayat> byUser(int idUser, int batas);
}
