package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class JdbcKursiPesananRepository implements KursiPesananRepository {

    private static final RowMapper<KursiBaris> MAPPER = (rs, i) -> {
        Timestamp t = rs.getTimestamp("locked_until");
        return new KursiBaris(rs.getInt("id_kursi"), rs.getInt("id_tiket"), rs.getString("nomor"),
                StatusKursi.fromDb(rs.getString("status")), t == null ? null : t.toLocalDateTime());
    };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcKursiPesananRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<KursiBaris> kunciUntukUpdate(List<Integer> idKursi) {
        String sql = """
                SELECT id_kursi, id_tiket, nomor, status, locked_until
                FROM kursi WHERE id_kursi IN (:ids) ORDER BY id_kursi FOR UPDATE
                """;
        return jdbc.query(sql, new MapSqlParameterSource("ids", idKursi), MAPPER);
    }

    @Override
    public void tandaiPending(List<Integer> idKursi, LocalDateTime sampai) {
        jdbc.update("UPDATE kursi SET status = 'Pending', locked_until = :sampai WHERE id_kursi IN (:ids)",
                new MapSqlParameterSource("ids", idKursi).addValue("sampai", sampai));
    }

    @Override
    public void tandaiTerjual(List<Integer> idKursi) {
        if (idKursi.isEmpty()) {
            return;
        }
        jdbc.update("UPDATE kursi SET status = 'Terjual', locked_until = NULL WHERE id_kursi IN (:ids)",
                new MapSqlParameterSource("ids", idKursi));
    }

    @Override
    public void lepas(List<Integer> idKursi) {
        if (idKursi.isEmpty()) {
            return;
        }
        jdbc.update("UPDATE kursi SET status = 'Tersedia', locked_until = NULL WHERE id_kursi IN (:ids)",
                new MapSqlParameterSource("ids", idKursi));
    }

    @Override
    public List<KursiBaris> daftarByTiket(int idTiket) {
        return jdbc.query("""
                SELECT id_kursi, id_tiket, nomor, status, locked_until
                FROM kursi WHERE id_tiket = :id ORDER BY nomor
                """, new MapSqlParameterSource("id", idTiket), MAPPER);
    }

    @Override
    public List<Integer> idPemesananKedaluwarsa(LocalDateTime sekarang) {
        String sql = """
                SELECT DISTINCT p.id_pemesanan
                FROM pemesanan p
                JOIN detail_pemesanan d ON d.id_pemesanan = p.id_pemesanan
                JOIN kursi k ON k.id_kursi = d.id_kursi
                WHERE p.status_pesanan = 'Menunggu Pembayaran'
                  AND k.status = 'Pending' AND k.locked_until <= :sekarang
                  AND NOT EXISTS (SELECT 1 FROM transaksi t
                                  WHERE t.id_pemesanan = p.id_pemesanan AND t.status_transaksi = 'Perlu Verifikasi')
                ORDER BY p.id_pemesanan
                """;
        return jdbc.queryForList(sql, new MapSqlParameterSource("sekarang", sekarang), Integer.class);
    }
}
