package com.konser.ticketing.pembayaran.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class JdbcETicketRepository implements ETicketRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcETicketRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(int idTransaksi, int idKursi, String kodeTiket, LocalDateTime terbit) {
        jdbc.update("""
                INSERT INTO e_ticket (id_transaksi, id_kursi, kode_tiket, issued_at)
                VALUES (:t, :k, :kode, :terbit)
                """, new MapSqlParameterSource("t", idTransaksi).addValue("k", idKursi)
                .addValue("kode", kodeTiket).addValue("terbit", terbit));
    }

    @Override
    public List<String> kodeByPemesanan(int idPemesanan) {
        return jdbc.queryForList("""
                SELECT e.kode_tiket FROM e_ticket e JOIN transaksi t ON t.id_transaksi = e.id_transaksi
                WHERE t.id_pemesanan = :id ORDER BY e.id_eticket
                """, new MapSqlParameterSource("id", idPemesanan), String.class);
    }
}
