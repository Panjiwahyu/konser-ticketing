package com.konser.ticketing.pembayaran.repository;

import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.Transaksi;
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
public class JdbcTransaksiRepository implements TransaksiRepository {

    private static final String KOLOM = """
            t.id_transaksi, t.id_pemesanan, t.tanggal, t.status_transaksi, t.alasan_verifikasi,
            t.sumber_finalisasi, t.id_admin, t.catatan, t.finalized_at
            """;

    private static final RowMapper<Transaksi> MAPPER = (rs, i) -> {
        String sumber = rs.getString("sumber_finalisasi");
        int admin = rs.getInt("id_admin");
        Integer idAdmin = rs.wasNull() ? null : admin;
        Timestamp fin = rs.getTimestamp("finalized_at");
        return new Transaksi(rs.getInt("id_transaksi"), rs.getInt("id_pemesanan"),
                rs.getTimestamp("tanggal").toLocalDateTime(), StatusTransaksi.fromDb(rs.getString("status_transaksi")),
                rs.getString("alasan_verifikasi"), sumber == null ? null : SumberFinalisasi.fromDb(sumber),
                idAdmin, rs.getString("catatan"), fin == null ? null : fin.toLocalDateTime());
    };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTransaksiRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int insertPending(int idPemesanan, LocalDateTime tanggal) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO transaksi (id_pemesanan, tanggal, status_transaksi) VALUES (:p, :t, 'Pending')",
                new MapSqlParameterSource("p", idPemesanan).addValue("t", tanggal), keys, new String[]{"id_transaksi"});
        return keys.getKey().intValue();
    }

    @Override
    public Optional<Transaksi> findById(int id) {
        return jdbc.query("SELECT " + KOLOM + " FROM transaksi t WHERE t.id_transaksi = :id",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Transaksi> findByIdForUpdate(int id) {
        return jdbc.query("SELECT " + KOLOM + " FROM transaksi t WHERE t.id_transaksi = :id FOR UPDATE",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Transaksi> findByPemesanan(int idPemesanan) {
        return jdbc.query("SELECT " + KOLOM + " FROM transaksi t WHERE t.id_pemesanan = :id",
                new MapSqlParameterSource("id", idPemesanan), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Transaksi> findByReferensi(String referensi) {
        return jdbc.query("SELECT " + KOLOM + """
                 FROM transaksi t JOIN pembayaran b ON b.id_pemesanan = t.id_pemesanan
                WHERE b.referensi_gateway = :ref
                """, new MapSqlParameterSource("ref", referensi), MAPPER).stream().findFirst();
    }

    @Override
    public void tandai(int id, StatusTransaksi status, String alasan, SumberFinalisasi sumber,
                       Integer idAdmin, String catatan, LocalDateTime finalizedAt) {
        String sql = """
                UPDATE transaksi SET status_transaksi = :status, alasan_verifikasi = :alasan,
                       sumber_finalisasi = :sumber, id_admin = :admin, catatan = :catatan, finalized_at = :fin
                WHERE id_transaksi = :id
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("status", status.dbValue()).addValue("alasan", alasan)
                .addValue("sumber", sumber == null ? null : sumber.dbValue()).addValue("admin", idAdmin)
                .addValue("catatan", catatan).addValue("fin", finalizedAt).addValue("id", id));
    }
}
