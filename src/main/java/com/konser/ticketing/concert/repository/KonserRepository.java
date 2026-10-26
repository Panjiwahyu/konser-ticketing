package com.konser.ticketing.concert.repository;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;

import java.util.List;
import java.util.Optional;

public interface KonserRepository {

    List<KonserRingkasan> cariAktif(String kataKunci, int limit, int offset);

    int hitungAktif(String kataKunci);

    List<KonserRingkasan> semua(int limit, int offset);

    int hitungSemua();

    Optional<Konser> findById(int idKonser);

    int insert(Konser konser);

    void update(Konser konser);

    void ubahStatus(int idKonser, StatusKonser status);
}
