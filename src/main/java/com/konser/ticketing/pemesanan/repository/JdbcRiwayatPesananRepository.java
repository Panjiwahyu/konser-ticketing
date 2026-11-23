package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.BarisRiwayat;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcRiwayatPesananRepository implements RiwayatPesananRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcRiwayatPesananRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<BarisRiwayat> byUser(int idUser, int batas) {
        return jdbc.query("""
                SELECT p.id_pemesanan, ko.nama AS nama_konser, ko.tanggal AS tanggal_konser,
                       (SELECT COUNT(*) FROM detail_pemesanan d WHERE d.id_pemesanan = p.id_pemesanan) AS jumlah,
                       p.total, p.status_pesanan, tr.status_transaksi, p.created_at
                FROM pemesanan p
                JOIN tiket t ON t.id_tiket = (SELECT k.id_tiket FROM detail_pemesanan d
                                              JOIN kursi k ON k.id_kursi = d.id_kursi
                                              WHERE d.id_pemesanan = p.id_pemesanan ORDER BY d.id_detail LIMIT 1)
                JOIN konser ko ON ko.id_konser = t.id_konser
                LEFT JOIN transaksi tr ON tr.id_pemesanan = p.id_pemesanan
                WHERE p.id_user = :u
                ORDER BY p.created_at DESC, p.id_pemesanan DESC
                LIMIT :batas
                """, new MapSqlParameterSource("u", idUser).addValue("batas", batas),
                (rs, i) -> new BarisRiwayat(rs.getInt("id_pemesanan"), rs.getString("nama_konser"),
                        rs.getTimestamp("tanggal_konser").toLocalDateTime(), rs.getInt("jumlah"),
                        rs.getBigDecimal("total"), StatusPesanan.fromDb(rs.getString("status_pesanan")),
                        rs.getString("status_transaksi"), rs.getTimestamp("created_at").toLocalDateTime()));
    }
}
