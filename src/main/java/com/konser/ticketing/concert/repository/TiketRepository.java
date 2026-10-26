package com.konser.ticketing.concert.repository;

import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TiketRepository {

    List<TiketStok> findByKonser(int idKonser);

    Optional<Tiket> findById(int idTiket);

    int insert(Tiket tiket);

    void updateKategoriHarga(int idTiket, String kategori, BigDecimal harga);

    /** True bila ada kursi tiket ini yang pernah masuk detail pemesanan. */
    boolean sudahDipesan(int idTiket);

    void delete(int idTiket);
}
