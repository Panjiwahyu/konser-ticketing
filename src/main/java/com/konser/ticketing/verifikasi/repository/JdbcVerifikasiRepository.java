package com.konser.ticketing.verifikasi.repository;

import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.verifikasi.model.BarisVerifikasi;
import com.konser.ticketing.verifikasi.model.Keputusan;
import com.konser.ticketing.verifikasi.model.LogVerifikasi;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcVerifikasiRepository implements VerifikasiRepository {

    private static final String DASAR = """
            SELECT tr.id_transaksi, tr.id_pemesanan, tr.tanggal, tr.status_transaksi, tr.alasan_verifikasi,
                   p.total, p.status_pesanan, u.nama AS nama_pelanggan, u.email AS email_pelanggan,
                   b.metode, b.referensi_gateway, ko.nama AS nama_konser,
                   (SELECT COUNT(*) FROM detail_pemesanan d WHERE d.id_pemesanan = p.id_pemesanan) AS jumlah,
                   (SELECT GROUP_CONCAT(k2.nomor ORDER BY k2.id_kursi SEPARATOR ', ')
                      FROM detail_pemesanan d2 JOIN kursi k2 ON k2.id_kursi = d2.id_kursi
                     WHERE d2.id_pemesanan = p.id_pemesanan) AS kursi
            FROM transaksi tr
            JOIN pemesanan p ON p.id_pemesanan = tr.id_pemesanan
            JOIN `user` u ON u.id_user = p.id_user
            JOIN pembayaran b ON b.id_pemesanan = p.id_pemesanan
            JOIN tiket t ON t.id_tiket = (SELECT k.id_tiket FROM detail_pemesanan d
                                          JOIN kursi k ON k.id_kursi = d.id_kursi
                                          WHERE d.id_pemesanan = p.id_pemesanan ORDER BY d.id_detail LIMIT 1)
            JOIN konser ko ON ko.id_konser = t.id_konser
            """;

    private static final RowMapper<BarisVerifikasi> BARIS = (rs, i) -> new BarisVerifikasi(
            rs.getInt("id_transaksi"), rs.getInt("id_pemesanan"), rs.getString("nama_pelanggan"),
            rs.getString("email_pelanggan"), rs.getString("nama_konser"), rs.getString("kursi"),
            rs.getInt("jumlah"), rs.getBigDecimal("total"), rs.getString("metode"),
            rs.getString("referensi_gateway"), StatusTransaksi.fromDb(rs.getString("status_transaksi")),
            rs.getString("alasan_verifikasi"), StatusPesanan.fromDb(rs.getString("status_pesanan")),
            rs.getTimestamp("tanggal").toLocalDateTime());

    private static final String LOG_DASAR = """
            SELECT l.id_log, l.id_transaksi, u.nama AS nama_admin, l.keputusan, l.catatan, l.status_gateway, l.created_at
            FROM log_verifikasi l JOIN `user` u ON u.id_user = l.id_admin
            """;

    private static final RowMapper<LogVerifikasi> LOG = (rs, i) -> new LogVerifikasi(
            rs.getInt("id_log"), rs.getInt("id_transaksi"), rs.getString("nama_admin"),
            Keputusan.fromDb(rs.getString("keputusan")), rs.getString("catatan"), rs.getString("status_gateway"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcVerifikasiRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<BarisVerifikasi> antrean() {
        return jdbc.query(DASAR + " WHERE tr.status_transaksi = 'Perlu Verifikasi' ORDER BY tr.tanggal, tr.id_transaksi",
                new MapSqlParameterSource(), BARIS);
    }

    @Override
    public Optional<BarisVerifikasi> rincian(int idTransaksi) {
        return jdbc.query(DASAR + " WHERE tr.id_transaksi = :id", new MapSqlParameterSource("id", idTransaksi), BARIS)
                .stream().findFirst();
    }

    @Override
    public void catatLog(int idTransaksi, int idAdmin, Keputusan keputusan, String catatan, String statusGateway,
                         LocalDateTime waktu) {
        jdbc.update("""
                INSERT INTO log_verifikasi (id_transaksi, id_admin, keputusan, catatan, status_gateway, created_at)
                VALUES (:t, :a, :k, :c, :g, :w)
                """, new MapSqlParameterSource("t", idTransaksi).addValue("a", idAdmin)
                .addValue("k", keputusan.dbValue()).addValue("c", catatan).addValue("g", statusGateway)
                .addValue("w", waktu));
    }

    @Override
    public List<LogVerifikasi> logUntuk(int idTransaksi) {
        return jdbc.query(LOG_DASAR + " WHERE l.id_transaksi = :id ORDER BY l.id_log",
                new MapSqlParameterSource("id", idTransaksi), LOG);
    }

    @Override
    public List<LogVerifikasi> terbaru(int batas) {
        return jdbc.query(LOG_DASAR + " ORDER BY l.created_at DESC, l.id_log DESC LIMIT :n",
                new MapSqlParameterSource("n", batas), LOG);
    }
}
