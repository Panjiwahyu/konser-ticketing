package com.konser.ticketing.concert.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcKursiRepository implements KursiRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcKursiRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void buatKursi(int idTiket, int jumlah) {
        String sql = "INSERT INTO kursi (id_tiket, nomor, status) VALUES (:tiket, :nomor, 'Tersedia')";
        SqlParameterSource[] batch = new SqlParameterSource[jumlah];
        for (int i = 0; i < jumlah; i++) {
            batch[i] = new MapSqlParameterSource()
                    .addValue("tiket", idTiket)
                    .addValue("nomor", String.format("%03d", i + 1));
        }
        jdbc.batchUpdate(sql, batch);
    }

    @Override
    public void hapusByTiket(int idTiket) {
        jdbc.update("DELETE FROM kursi WHERE id_tiket = :id", new MapSqlParameterSource("id", idTiket));
    }
}
