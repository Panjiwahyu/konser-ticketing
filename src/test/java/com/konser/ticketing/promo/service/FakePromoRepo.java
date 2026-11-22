package com.konser.ticketing.promo.service;

import com.konser.ticketing.promo.model.Promo;
import com.konser.ticketing.promo.repository.PromoRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repository palsu di memori untuk test. */
public class FakePromoRepo implements PromoRepository {

    public final Map<Integer, Promo> data = new LinkedHashMap<>();
    private int seq = 0;

    public List<Promo> findAll() { return new ArrayList<>(data.values()); }

    public Optional<Promo> findById(int id) { return Optional.ofNullable(data.get(id)); }

    public Optional<Promo> findByKode(String kode) {
        return data.values().stream().filter(p -> p.kode().equals(kode)).findFirst();
    }

    public int insert(Promo p) {
        int id = ++seq;
        data.put(id, new Promo(id, p.kode(), p.tipe(), p.nilai(), p.berlakuMulai(), p.berlakuSampai(), p.kuota()));
        return id;
    }

    public void update(Promo p) { data.put(p.idPromo(), p); }

    public void kembalikanKuota(int id) {
        Promo p = data.get(id);
        if (p.kuota() == null) return;
        data.put(id, new Promo(id, p.kode(), p.tipe(), p.nilai(), p.berlakuMulai(), p.berlakuSampai(), p.kuota() + 1));
    }

    public boolean pakaiKuota(int id) {
        Promo p = data.get(id);
        if (p.kuota() == null) return true;
        if (p.kuota() <= 0) return false;
        data.put(id, new Promo(id, p.kode(), p.tipe(), p.nilai(), p.berlakuMulai(), p.berlakuSampai(), p.kuota() - 1));
        return true;
    }
}
