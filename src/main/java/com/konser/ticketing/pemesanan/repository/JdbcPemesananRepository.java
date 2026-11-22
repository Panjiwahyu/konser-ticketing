package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.BarisDetail;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcPemesananRepository implements PemesananRepository {

    private static final String KOLOM = """
            id_pemesanan, id_user, id_promo, jumlah, subtotal, potongan, total, status_pesanan, created_at
            """;

    private static final RowMapper<Pemesanan> MAPPER = (rs, i) -> {
        int promo = rs.getInt("id_promo");
        Integer idPromo = rs.wasNull() ? null : promo;
        return new Pemesanan(rs.getInt("id_pemesanan"), rs.getInt("id_user"), idPromo, rs.getInt("jumlah"),
                rs.getBigDecimal("subtotal"), rs.getBigDecimal("potongan"), rs.getBigDecimal("total"),
                StatusPesanan.fromDb(rs.getString("status_pesanan")),
                rs.getTimestamp("created_at").toLocalDateTime());
    };

    private static final RowMapper<BarisDetail> DETAIL_MAPPER = (rs, i) -> {
        Timestamp kunci = rs.getTimestamp("locked_until");
        return new BarisDetail(rs.getInt("id_kursi"), rs.getString("nomor"), rs.getBigDecimal("harga"),
                rs.getString("kategori"), rs.getString("nama"), rs.getTimestamp("tanggal").toLocalDateTime(),
                rs.getString("lokasi"), StatusKursi.fromDb(rs.getString("status")),
                kunci == null ? null : kunci.toLocalDateTime());
    };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcPemesananRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int insert(Pemesanan p) {
        String sql = """
                INSERT INTO pemesanan (id_user, id_promo, jumlah, subtotal, potongan, total, status_pesanan, created_at)
                VALUES (:user, :promo, :jumlah, :subtotal, :potongan, :total, :status, :dibuat)
                """;
        MapSqlParameterSource param = new MapSqlParameterSource()
                .addValue("user", p.idUser()).addValue("promo", p.idPromo()).addValue("jumlah", p.jumlah())
                .addValue("subtotal", p.subtotal()).addValue("potongan", p.potongan())
                .addValue("total", p.total()).addValue("status", p.status().dbValue())
                .addValue("dibuat", p.createdAt());
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, param, keys, new String[]{"id_pemesanan"});
        return keys.getKey().intValue();
    }

    @Override
    public void insertDetail(int idPemesanan, int idKursi, BigDecimal harga) {
        jdbc.update("INSERT INTO detail_pemesanan (id_pemesanan, id_kursi, harga) VALUES (:p, :k, :h)",
                new MapSqlParameterSource("p", idPemesanan).addValue("k", idKursi).addValue("h", harga));
    }

    @Override
    public Optional<Pemesanan> findById(int id) {
        return jdbc.query("SELECT " + KOLOM + " FROM pemesanan WHERE id_pemesanan = :id",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Pemesanan> findByIdForUpdate(int id) {
        return jdbc.query("SELECT " + KOLOM + " FROM pemesanan WHERE id_pemesanan = :id FOR UPDATE",
                new MapSqlParameterSource("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public void ubahStatus(int id, StatusPesanan status) {
        jdbc.update("UPDATE pemesanan SET status_pesanan = :s WHERE id_pemesanan = :id",
                new MapSqlParameterSource("s", status.dbValue()).addValue("id", id));
    }

    @Override
    public List<Integer> idKursiByPemesanan(int id) {
        return jdbc.queryForList("SELECT id_kursi FROM detail_pemesanan WHERE id_pemesanan = :id ORDER BY id_kursi",
                new MapSqlParameterSource("id", id), Integer.class);
    }

    @Override
    public List<BarisDetail> detail(int id) {
        String sql = """
                SELECT k.id_kursi, k.nomor, k.status, k.locked_until, d.harga,
                       t.kategori, c.nama, c.tanggal, c.lokasi
                FROM detail_pemesanan d
                JOIN kursi k ON k.id_kursi = d.id_kursi
                JOIN tiket t ON t.id_tiket = k.id_tiket
                JOIN konser c ON c.id_konser = t.id_konser
                WHERE d.id_pemesanan = :id ORDER BY k.nomor
                """;
        return jdbc.query(sql, new MapSqlParameterSource("id", id), DETAIL_MAPPER);
    }
}
