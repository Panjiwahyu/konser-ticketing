package com.konser.ticketing.promo.repository;

import com.konser.ticketing.promo.model.Promo;

import java.util.List;
import java.util.Optional;

public interface PromoRepository {

    List<Promo> findAll();

    Optional<Promo> findById(int idPromo);

    Optional<Promo> findByKode(String kode);

    int insert(Promo promo);

    void update(Promo promo);

    /**
     * Mengurangi kuota satu pemakaian secara atomik. True bila berhasil
     * (kuota masih ada, atau promo tanpa batas). False bila kuota sudah habis.
     */
    boolean pakaiKuota(int idPromo);

    /** Mengembalikan satu pemakaian (pesanan dibatalkan atau kedaluwarsa). Tidak berefek pada promo tanpa batas. */
    void kembalikanKuota(int idPromo);
}
