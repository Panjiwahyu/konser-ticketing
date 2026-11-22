package com.konser.ticketing.promo.repository;

import com.konser.ticketing.promo.model.Promo;
import com.konser.ticketing.promo.model.TipeDiskon;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcPromoRepository implements PromoRepository {

    private static final String KOLOM =
            "id_promo, kode, tipe_diskon, nilai_diskon, berlaku_mulai, berlaku_sampai, kuota";

    private static final RowMapper<Promo> MAPPER = (rs, i) -> {
        int kuota = rs.getInt("kuota");
        Integer kuotaAtauNull = rs.wasNull() ? null : kuota;
        return new Promo(rs.getInt("id_promo"), rs.getString("kode"),
                TipeDiskon.fromDb(rs.getString("tipe_diskon")), rs.getBigDecimal("nilai_diskon"),
                rs.getObject("berlaku_mulai", LocalDate.class),
                rs.getObject("berlaku_sampai", LocalDate.class), kuotaAtauNull);
    };

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcPromoRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Promo> findAll() {
        return jdbc.query("SELECT " + KOLOM + " FROM promo ORDER BY berlaku_sampai DESC, id_promo DESC",
                MAPPER);
    }

    @Override
    public Optional<Promo> findById(int idPromo) {
        return jdbc.query("SELECT " + KOLOM + " FROM promo WHERE id_promo = :id",
                new MapSqlParameterSource("id", idPromo), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<Promo> findByKode(String kode) {
        return jdbc.query("SELECT " + KOLOM + " FROM promo WHERE kode = :kode",
                new MapSqlParameterSource("kode", kode), MAPPER).stream().findFirst();
    }

    @Override
    public int insert(Promo p) {
        String sql = """
                INSERT INTO promo (kode, tipe_diskon, nilai_diskon, berlaku_mulai, berlaku_sampai, kuota)
                VALUES (:kode, :tipe, :nilai, :mulai, :sampai, :kuota)
                """;
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(sql, parameter(p), keys, new String[]{"id_promo"});
        return keys.getKey().intValue();
    }

    @Override
    public void update(Promo p) {
        String sql = """
                UPDATE promo SET kode = :kode, tipe_diskon = :tipe, nilai_diskon = :nilai,
                       berlaku_mulai = :mulai, berlaku_sampai = :sampai, kuota = :kuota
                WHERE id_promo = :id
                """;
        jdbc.update(sql, parameter(p).addValue("id", p.idPromo()));
    }

    @Override
    public boolean pakaiKuota(int idPromo) {
        MapSqlParameterSource id = new MapSqlParameterSource("id", idPromo);
        // Satu pernyataan UPDATE bersyarat: dua pemakai bersamaan tidak bisa sama-sama melewati kuota terakhir.
        int berubah = jdbc.update(
                "UPDATE promo SET kuota = kuota - 1 WHERE id_promo = :id AND kuota > 0", id);
        if (berubah == 1) {
            return true;
        }
        Integer tanpaBatas = jdbc.queryForObject(
                "SELECT COUNT(*) FROM promo WHERE id_promo = :id AND kuota IS NULL", id, Integer.class);
        return tanpaBatas != null && tanpaBatas > 0;
    }

    @Override
    public void kembalikanKuota(int idPromo) {
        jdbc.update("UPDATE promo SET kuota = kuota + 1 WHERE id_promo = :id AND kuota IS NOT NULL",
                new MapSqlParameterSource("id", idPromo));
    }

    private static MapSqlParameterSource parameter(Promo p) {
        return new MapSqlParameterSource()
                .addValue("kode", p.kode())
                .addValue("tipe", p.tipe().dbValue())
                .addValue("nilai", p.nilai())
                .addValue("mulai", p.berlakuMulai())
                .addValue("sampai", p.berlakuSampai())
                .addValue("kuota", p.kuota());
    }
}
