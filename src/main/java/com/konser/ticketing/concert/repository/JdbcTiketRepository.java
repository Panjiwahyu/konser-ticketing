package com.konser.ticketing.concert.repository;

import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcTiketRepository implements TiketRepository {

    private static final RowMapper<Tiket> TIKET_MAPPER = (rs, i) -> new Tiket(
            rs.getInt("id_tiket"), rs.getInt("id_konser"), rs.getString("kategori"),
            rs.getBigDecimal("harga"), rs.getInt("kuota"));

    private static final RowMapper<TiketStok> STOK_MAPPER = (rs, i) ->
            new TiketStok(TIKET_MAPPER.mapRow(rs, i), rs.getInt("sisa"));

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTiketRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<TiketStok> findByKonser(int idKonser) {
        String sql = """
                SELECT t.id_tiket, t.id_konser, t.kategori, t.harga, t.kuota,
                       (SELECT COUNT(*) FROM kursi s WHERE s.id_tiket = t.id_tiket AND s.status = 'Tersedia') AS sisa
                FROM tiket t WHERE t.id_konser = :id ORDER BY t.harga DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("id", idKonser), STOK_MAPPER);
    }

    @Override
    public Optional<Tiket> findById(int idTiket) {
        String sql = "SELECT id_tiket, id_konser, kategori, harga, kuota FROM tiket WHERE id_tiket = :id";
        return jdbc.query(sql, new MapSqlParameterSource("id", idTiket), TIKET_MAPPER).stream().findFirst();
    }

    @Override
    public int insert(Tiket t) {
        String sql = "INSERT INTO tiket (id_konser, kategori, harga, kuota) VALUES (:konser, :kategori, :harga, :kuota)";
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("konser", t.idKonser()).addValue("kategori", t.kategori())
                .addValue("harga", t.harga()).addValue("kuota", t.kuota());
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, p, keys, new String[]{"id_tiket"});
        return keys.getKey().intValue();
    }

    @Override
    public void updateKategoriHarga(int idTiket, String kategori, BigDecimal harga) {
        jdbc.update("UPDATE tiket SET kategori = :k, harga = :h WHERE id_tiket = :id",
                new MapSqlParameterSource().addValue("k", kategori).addValue("h", harga).addValue("id", idTiket));
    }

    @Override
    public boolean sudahDipesan(int idTiket) {
        String sql = """
                SELECT COUNT(*) FROM detail_pemesanan d
                JOIN kursi s ON s.id_kursi = d.id_kursi WHERE s.id_tiket = :id
                """;
        Integer n = jdbc.queryForObject(sql, new MapSqlParameterSource("id", idTiket), Integer.class);
        return n != null && n > 0;
    }

    @Override
    public void delete(int idTiket) {
        jdbc.update("DELETE FROM tiket WHERE id_tiket = :id", new MapSqlParameterSource("id", idTiket));
    }
}
