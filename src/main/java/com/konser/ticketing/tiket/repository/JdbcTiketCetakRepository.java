package com.konser.ticketing.tiket.repository;

import com.konser.ticketing.tiket.model.TiketRincian;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcTiketCetakRepository implements TiketCetakRepository {

    private static final String DASAR = """
            SELECT e.kode_tiket, k.nomor, t.kategori, ko.nama AS nama_konser, ko.tanggal, ko.lokasi,
                   p.id_user, u.nama AS nama_pemilik, p.id_pemesanan, e.issued_at
            FROM e_ticket e
            JOIN transaksi tr ON tr.id_transaksi = e.id_transaksi
            JOIN pemesanan p ON p.id_pemesanan = tr.id_pemesanan
            JOIN `user` u ON u.id_user = p.id_user
            JOIN kursi k ON k.id_kursi = e.id_kursi
            JOIN tiket t ON t.id_tiket = k.id_tiket
            JOIN konser ko ON ko.id_konser = t.id_konser
            """;

    private static final RowMapper<TiketRincian> MAPPER = (rs, i) -> new TiketRincian(
            rs.getString("kode_tiket"), rs.getString("nomor"), rs.getString("kategori"),
            rs.getString("nama_konser"), rs.getTimestamp("tanggal").toLocalDateTime(), rs.getString("lokasi"),
            rs.getInt("id_user"), rs.getString("nama_pemilik"), rs.getInt("id_pemesanan"),
            rs.getTimestamp("issued_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcTiketCetakRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<TiketRincian> findByKode(String kode) {
        return jdbc.query(DASAR + " WHERE e.kode_tiket = :kode", new MapSqlParameterSource("kode", kode), MAPPER)
                .stream().findFirst();
    }

    @Override
    public List<TiketRincian> byPemesanan(int idPemesanan) {
        return jdbc.query(DASAR + " WHERE p.id_pemesanan = :id ORDER BY e.id_eticket",
                new MapSqlParameterSource("id", idPemesanan), MAPPER);
    }
}
