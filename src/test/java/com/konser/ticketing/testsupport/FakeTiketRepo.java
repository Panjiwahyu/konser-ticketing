package com.konser.ticketing.testsupport;

import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;
import com.konser.ticketing.concert.repository.TiketRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FakeTiketRepo implements TiketRepository {
    public final Map<Integer, Tiket> data = new HashMap<>();

    public List<TiketStok> findByKonser(int idKonser) { throw new UnsupportedOperationException(); }
    public Optional<Tiket> findById(int id) { return Optional.ofNullable(data.get(id)); }
    public int insert(Tiket t) { throw new UnsupportedOperationException(); }
    public void updateKategoriHarga(int id, String k, BigDecimal h) { throw new UnsupportedOperationException(); }
    public boolean sudahDipesan(int id) { throw new UnsupportedOperationException(); }
    public void delete(int id) { throw new UnsupportedOperationException(); }
}
