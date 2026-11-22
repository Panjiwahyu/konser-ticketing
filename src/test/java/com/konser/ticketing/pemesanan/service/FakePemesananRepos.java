package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.pemesanan.model.BarisDetail;
import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Repository palsu di memori. Tidak menguji kunci database; itu tugas test konkurensi. */
public class FakePemesananRepos {

    public static class Kursi implements KursiPesananRepository {
        public final Map<Integer, KursiBaris> data = new TreeMap<>();
        public final List<List<Integer>> panggilanKunci = new ArrayList<>();
        public final PemesananRepos pemesanan;

        public Kursi(PemesananRepos pemesanan) {
            this.pemesanan = pemesanan;
        }

        public void tambah(int id, int idTiket, String nomor) {
            data.put(id, new KursiBaris(id, idTiket, nomor, StatusKursi.TERSEDIA, null));
        }

        public List<KursiBaris> kunciUntukUpdate(List<Integer> ids) {
            panggilanKunci.add(new ArrayList<>(ids));
            return ids.stream().map(data::get).filter(k -> k != null).toList();
        }

        public void tandaiTerjual(List<Integer> ids) {
            for (int id : ids) {
                KursiBaris k = data.get(id);
                data.put(id, new KursiBaris(id, k.idTiket(), k.nomor(), StatusKursi.TERJUAL, null));
            }
        }

        public void tandaiPending(List<Integer> ids, LocalDateTime sampai) {
            for (int id : ids) {
                KursiBaris k = data.get(id);
                data.put(id, new KursiBaris(id, k.idTiket(), k.nomor(), StatusKursi.PENDING, sampai));
            }
        }

        public void lepas(List<Integer> ids) {
            for (int id : ids) {
                KursiBaris k = data.get(id);
                data.put(id, new KursiBaris(id, k.idTiket(), k.nomor(), StatusKursi.TERSEDIA, null));
            }
        }

        public List<KursiBaris> daftarByTiket(int idTiket) {
            return data.values().stream().filter(k -> k.idTiket() == idTiket).toList();
        }

        public List<Integer> idPemesananKedaluwarsa(LocalDateTime sekarang) {
            List<Integer> hasil = new ArrayList<>();
            for (Pemesanan p : pemesanan.data.values()) {
                if (p.status() != StatusPesanan.MENUNGGU_PEMBAYARAN) continue;
                boolean lewat = pemesanan.detail.getOrDefault(p.idPemesanan(), List.of()).stream()
                        .map(data::get)
                        .anyMatch(k -> k.status() == StatusKursi.PENDING && !k.lockedUntil().isAfter(sekarang));
                if (lewat) hasil.add(p.idPemesanan());
            }
            return hasil;
        }
    }

    public static class PemesananRepos implements PemesananRepository {
        public final Map<Integer, Pemesanan> data = new LinkedHashMap<>();
        public final Map<Integer, List<Integer>> detail = new LinkedHashMap<>();
        private int seq = 0;

        public int insert(Pemesanan p) {
            int id = ++seq;
            data.put(id, new Pemesanan(id, p.idUser(), p.idPromo(), p.jumlah(), p.subtotal(), p.potongan(),
                    p.total(), p.status(), p.createdAt()));
            return id;
        }

        public void insertDetail(int idPemesanan, int idKursi, BigDecimal harga) {
            detail.computeIfAbsent(idPemesanan, k -> new ArrayList<>()).add(idKursi);
        }

        public Optional<Pemesanan> findById(int id) { return Optional.ofNullable(data.get(id)); }
        public Optional<Pemesanan> findByIdForUpdate(int id) { return findById(id); }

        public void ubahStatus(int id, StatusPesanan s) {
            Pemesanan p = data.get(id);
            data.put(id, new Pemesanan(id, p.idUser(), p.idPromo(), p.jumlah(), p.subtotal(), p.potongan(),
                    p.total(), s, p.createdAt()));
        }

        public List<Integer> idKursiByPemesanan(int id) {
            return detail.getOrDefault(id, List.of()).stream().sorted().toList();
        }

        public List<BarisDetail> detail(int id) { throw new UnsupportedOperationException(); }
    }
}
