package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.BarisDetail;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusPesanan;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PemesananRepository {

    int insert(Pemesanan pemesanan);

    void insertDetail(int idPemesanan, int idKursi, BigDecimal harga);

    Optional<Pemesanan> findById(int idPemesanan);

    /** Membaca ulang dengan kunci baris; hanya di dalam transaksi, SETELAH kursinya dikunci. */
    Optional<Pemesanan> findByIdForUpdate(int idPemesanan);

    void ubahStatus(int idPemesanan, StatusPesanan status);

    /** Id kursi pada pesanan, terurut naik. */
    List<Integer> idKursiByPemesanan(int idPemesanan);

    List<BarisDetail> detail(int idPemesanan);
}
