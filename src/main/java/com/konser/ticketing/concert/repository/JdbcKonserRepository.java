package com.konser.ticketing.concert.repository;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcKonserRepository implements KonserRepository {

    private static final String RINGKASAN_SELECT = """
            SELECT k.id_konser, k.nama, k.tanggal, k.lokasi, k.status,
                   (SELECT MIN(t.harga) FROM tiket t WHERE t.id_konser = k.id_konser) AS harga_mulai,
                   (SELECT COUNT(*) FROM kursi s JOIN tiket t ON s.id_tiket = t.id_tiket
                     WHERE t.id_konser = k.id_konser AND s.status = 'Tersedia') AS sisa
            FROM konser k
            """;

    private static final RowMapper<Konser> KONSER_MAPPER = (rs, i) -> new Konser(
            rs.getInt("id_konser"),
            rs.getString("nama"),
            rs.getTimestamp("tanggal").toLocalDateTime(),
            rs.getString("lokasi"),
            StatusKonser.fromDb(rs.getString("status")));

    private static final RowMapper<KonserRingkasan> RINGKASAN_MAPPER = (rs, i) ->
            new KonserRingkasan(KONSER_MAPPER.mapRow(rs, i), rs.getBigDecimal("harga_mulai"), rs.getInt("sisa"));

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcKonserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static String like(String kataKunci) {
        return "%" + (kataKunci == null ? "" : kataKunci.trim()) + "%";
    }

    @Override
    public List<KonserRingkasan> cariAktif(String kataKunci, int limit, int offset) {
        String sql = RINGKASAN_SELECT + """
                WHERE k.status = 'aktif' AND (k.nama LIKE :q OR k.lokasi LIKE :q)
                ORDER BY k.tanggal ASC
                LIMIT :limit OFFSET :offset
                """;
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("q", like(kataKunci)).addValue("limit", limit).addValue("offset", offset);
        return jdbc.query(sql, p, RINGKASAN_MAPPER);
    }

    @Override
    public int hitungAktif(String kataKunci) {
        String sql = "SELECT COUNT(*) FROM konser WHERE status = 'aktif' AND (nama LIKE :q OR lokasi LIKE :q)";
        Integer n = jdbc.queryForObject(sql, new MapSqlParameterSource("q", like(kataKunci)), Integer.class);
        return n == null ? 0 : n;
    }

    @Override
    public List<KonserRingkasan> semua(int limit, int offset) {
        String sql = RINGKASAN_SELECT + " ORDER BY k.tanggal DESC LIMIT :limit OFFSET :offset";
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("limit", limit).addValue("offset", offset);
        return jdbc.query(sql, p, RINGKASAN_MAPPER);
    }

    @Override
    public int hitungSemua() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM konser", new MapSqlParameterSource(), Integer.class);
        return n == null ? 0 : n;
    }

    @Override
    public Optional<Konser> findById(int idKonser) {
        String sql = "SELECT id_konser, nama, tanggal, lokasi, status FROM konser WHERE id_konser = :id";
        return jdbc.query(sql, new MapSqlParameterSource("id", idKonser), KONSER_MAPPER).stream().findFirst();
    }

    @Override
    public int insert(Konser k) {
        String sql = "INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (:nama, :tanggal, :lokasi, :status)";
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("nama", k.nama())
                .addValue("tanggal", java.sql.Timestamp.valueOf(k.tanggal()))
                .addValue("lokasi", k.lokasi())
                .addValue("status", k.status().dbValue());
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, p, keys, new String[]{"id_konser"});
        return keys.getKey().intValue();
    }

    @Override
    public void update(Konser k) {
        String sql = "UPDATE konser SET nama = :nama, tanggal = :tanggal, lokasi = :lokasi WHERE id_konser = :id";
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("nama", k.nama())
                .addValue("tanggal", java.sql.Timestamp.valueOf(k.tanggal()))
                .addValue("lokasi", k.lokasi())
                .addValue("id", k.idKonser());
        jdbc.update(sql, p);
    }

    @Override
    public void ubahStatus(int idKonser, StatusKonser status) {
        jdbc.update("UPDATE konser SET status = :s WHERE id_konser = :id",
                new MapSqlParameterSource().addValue("s", status.dbValue()).addValue("id", idKonser));
    }
}
