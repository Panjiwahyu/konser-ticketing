package com.konser.ticketing.pembayaran.repository;

import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.Transaksi;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TransaksiRepository {

    int insertPending(int idPemesanan, LocalDateTime tanggal);

    Optional<Transaksi> findById(int idTransaksi);

    /** Membaca dengan kunci baris. Urutan kunci: kursi, pemesanan, baru transaksi. */
    Optional<Transaksi> findByIdForUpdate(int idTransaksi);

    Optional<Transaksi> findByPemesanan(int idPemesanan);

    Optional<Transaksi> findByReferensi(String referensiGateway);

    void tandai(int idTransaksi, StatusTransaksi status, String alasanVerifikasi, SumberFinalisasi sumber,
                Integer idAdmin, String catatan, LocalDateTime finalizedAt);
}
