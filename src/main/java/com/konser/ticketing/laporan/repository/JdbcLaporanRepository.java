package com.konser.ticketing.laporan.repository;

import com.konser.ticketing.laporan.model.BarisPenjualan;
import com.konser.ticketing.laporan.model.KonserPilihan;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class JdbcLaporanRepository implements LaporanRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcLaporanRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<BarisPenjualan> penjualan(LocalDateTime dari, LocalDateTime sampai, Integer idKonser) {
        return jdbc.query("""
                SELECT ko.id_konser, ko.nama AS nama_konser, t.kategori,
                       COUNT(*) AS jumlah_pesanan, SUM(p.jumlah) AS jumlah_tiket, SUM(p.total) AS pendapatan
                FROM transaksi tr
                JOIN pemesanan p ON p.id_pemesanan = tr.id_pemesanan
                JOIN tiket t ON t.id_tiket = (SELECT k.id_tiket FROM detail_pemesanan d
                                              JOIN kursi k ON k.id_kursi = d.id_kursi
                                              WHERE d.id_pemesanan = p.id_pemesanan ORDER BY d.id_detail LIMIT 1)
                JOIN konser ko ON ko.id_konser = t.id_konser
                WHERE tr.status_transaksi = 'Sukses'
                  AND tr.finalized_at >= :dari AND tr.finalized_at < :sampai
                  AND (:konser IS NULL OR ko.id_konser = :konser)
                GROUP BY ko.id_konser, ko.nama, t.id_tiket, t.kategori
                ORDER BY pendapatan DESC, ko.nama, t.kategori
                """, new MapSqlParameterSource("dari", dari).addValue("sampai", sampai)
                        .addValue("konser", idKonser, Types.INTEGER),
                (rs, i) -> new BarisPenjualan(rs.getInt("id_konser"), rs.getString("nama_konser"),
                        rs.getString("kategori"), rs.getInt("jumlah_pesanan"), rs.getInt("jumlah_tiket"),
                        rs.getBigDecimal("pendapatan")));
    }

    @Override
    public int jumlahTransaksi(StatusTransaksi status) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM transaksi WHERE status_transaksi = :s",
                new MapSqlParameterSource("s", status.dbValue()), Integer.class);
        return n == null ? 0 : n;
    }

    @Override
    public List<KonserPilihan> daftarKonser() {
        return jdbc.query("SELECT id_konser, nama FROM konser ORDER BY nama, id_konser",
                new MapSqlParameterSource(), (rs, i) -> new KonserPilihan(rs.getInt("id_konser"), rs.getString("nama")));
    }

    @Override
    public void catatLaporan(int idAdmin, LocalDate tanggal, LocalDate mulai, LocalDate akhir, BigDecimal totalPenjualan) {
        jdbc.update("""
                INSERT INTO laporan (id_user, tanggal, periode_mulai, periode_akhir, total_penjualan)
                VALUES (:u, :t, :m, :a, :total)
                """, new MapSqlParameterSource("u", idAdmin).addValue("t", tanggal).addValue("m", mulai)
                .addValue("a", akhir).addValue("total", totalPenjualan));
    }
}
