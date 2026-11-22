package com.konser.ticketing.pembayaran.repository;

import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.model.StatusBayar;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PembayaranRepository {

    int insert(Pembayaran pembayaran);

    Optional<Pembayaran> findByPemesanan(int idPemesanan);

    Optional<Pembayaran> findByReferensi(String referensi);

    void ubahStatus(int idPemesanan, StatusBayar status, LocalDateTime paidAt);
}
