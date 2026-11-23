package com.konser.ticketing.tiket.repository;

import com.konser.ticketing.tiket.model.TiketRincian;

import java.util.List;
import java.util.Optional;

/** Pembacaan e-ticket lengkap (gabungan kursi, kategori, konser, pemilik). */
public interface TiketCetakRepository {

    Optional<TiketRincian> findByKode(String kode);

    /** E-ticket sebuah pesanan, terurut menurut id e-ticket. */
    List<TiketRincian> byPemesanan(int idPemesanan);
}
