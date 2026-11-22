package com.konser.ticketing.pembayaran.repository;

import java.time.LocalDateTime;
import java.util.List;

public interface ETicketRepository {

    void insert(int idTransaksi, int idKursi, String kodeTiket, LocalDateTime terbit);

    /** Kode e-ticket untuk satu pesanan, terurut sesuai penerbitan. */
    List<String> kodeByPemesanan(int idPemesanan);
}
