package com.konser.ticketing.testsupport;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.repository.KonserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FakeKonserRepo implements KonserRepository {
    public final Map<Integer, Konser> data = new HashMap<>();

    public List<KonserRingkasan> cariAktif(String q, int l, int o) { throw new UnsupportedOperationException(); }
    public int hitungAktif(String q) { throw new UnsupportedOperationException(); }
    public List<KonserRingkasan> semua(int l, int o) { throw new UnsupportedOperationException(); }
    public int hitungSemua() { throw new UnsupportedOperationException(); }
    public Optional<Konser> findById(int id) { return Optional.ofNullable(data.get(id)); }
    public int insert(Konser k) { throw new UnsupportedOperationException(); }
    public void update(Konser k) { throw new UnsupportedOperationException(); }
    public void ubahStatus(int id, StatusKonser s) { throw new UnsupportedOperationException(); }
}
