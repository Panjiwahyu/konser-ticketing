package com.konser.ticketing.pembayaran.repository;

import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.model.StatusBayar;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class JdbcPembayaranRepository implements PembayaranRepository {

    private static final String KOLOM = "id_pembayaran, id_pemesanan, metode, referensi_gateway, status_bayar, paid_at";

    private static final RowMapper<Pembayaran> MAPPER = (rs, i) -> {
        Timestamp t = rs.getTimestamp("paid_at");
        return new Pembayaran(rs.getInt("id_pembayaran"), rs.getInt("id_pemesanan"), rs.getString("metode"),
                rs.getString("referensi_gateway"), StatusBayar.fromDb(rs.getString("status_bayar")),
                t == null ? null : t.toLocalDateTime());
    };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcPembayaranRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int insert(Pembayaran p) {
        String sql = """
                INSERT INTO pembayaran (id_pemesanan, metode, referensi_gateway, status_bayar, paid_at)
                VALUES (:pesanan, :metode, :ref, :status, :paid)
                """;
        MapSqlParameterSource param = new MapSqlParameterSource()
                .addValue("pesanan", p.idPemesanan()).addValue("metode", p.metode())
                .addValue("ref", p.referensiGateway()).addValue("status", p.status().dbValue())
                .addValue("paid", p.paidAt());
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, param, keys, new String[]{"id_pembayaran"});
        return keys.getKey().intValue();
    }

    @Override
    public Optional<Pembayaran> findByPemesanan(int idPemesanan) {
        return jdbc.query("SELECT " + KOLOM + " FROM pembayaran WHERE id_pemesanan = :id",
                new MapSqlParameterSource("id", idPemesanan), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Pembayaran> findByReferensi(String referensi) {
        return jdbc.query("SELECT " + KOLOM + " FROM pembayaran WHERE referensi_gateway = :ref",
                new MapSqlParameterSource("ref", referensi), MAPPER).stream().findFirst();
    }

    @Override
    public void ubahStatus(int idPemesanan, StatusBayar status, LocalDateTime paidAt) {
        jdbc.update("UPDATE pembayaran SET status_bayar = :s, paid_at = :paid WHERE id_pemesanan = :id",
                new MapSqlParameterSource("s", status.dbValue()).addValue("paid", paidAt).addValue("id", idPemesanan));
    }
}
