package com.konser.ticketing.concert.repository;

public interface KursiRepository {

    /** Membuat kursi bernomor 001..N berstatus Tersedia untuk satu kategori tiket. */
    void buatKursi(int idTiket, int jumlah);

    void hapusByTiket(int idTiket);
}
