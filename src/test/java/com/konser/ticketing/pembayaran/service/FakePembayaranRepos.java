package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.repository.ETicketRepository;
import com.konser.ticketing.pembayaran.repository.PembayaranRepository;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repository palsu di memori untuk pembayaran, transaksi, dan e-ticket. */
public class FakePembayaranRepos {

    public static class Pembayaran implements PembayaranRepository {
        public final Map<Integer, com.konser.ticketing.pembayaran.model.Pembayaran> data = new LinkedHashMap<>();
        private int seq = 0;

        public int insert(com.konser.ticketing.pembayaran.model.Pembayaran p) {
            int id = ++seq;
            data.put(id, new com.konser.ticketing.pembayaran.model.Pembayaran(id, p.idPemesanan(), p.metode(),
                    p.referensiGateway(), p.status(), p.paidAt()));
            return id;
        }

        public Optional<com.konser.ticketing.pembayaran.model.Pembayaran> findByPemesanan(int idPemesanan) {
            return data.values().stream().filter(p -> p.idPemesanan() == idPemesanan).findFirst();
        }

        public Optional<com.konser.ticketing.pembayaran.model.Pembayaran> findByReferensi(String ref) {
            return data.values().stream().filter(p -> p.referensiGateway().equals(ref)).findFirst();
        }

        public void ubahStatus(int idPemesanan, StatusBayar status, LocalDateTime paidAt) {
            data.replaceAll((id, p) -> p.idPemesanan() != idPemesanan ? p
                    : new com.konser.ticketing.pembayaran.model.Pembayaran(id, p.idPemesanan(), p.metode(),
                            p.referensiGateway(), status, paidAt));
        }
    }

    public static class Transaksi implements TransaksiRepository {
        public final Map<Integer, com.konser.ticketing.pembayaran.model.Transaksi> data = new LinkedHashMap<>();
        public Pembayaran pembayaran;               // untuk findByReferensi (opsional)
        private int seq = 0;

        public int insertPending(int idPemesanan, LocalDateTime tanggal) {
            int id = ++seq;
            data.put(id, new com.konser.ticketing.pembayaran.model.Transaksi(id, idPemesanan, tanggal,
                    StatusTransaksi.PENDING, null, null, null, null, null));
            return id;
        }

        public Optional<com.konser.ticketing.pembayaran.model.Transaksi> findById(int id) {
            return Optional.ofNullable(data.get(id));
        }

        public Optional<com.konser.ticketing.pembayaran.model.Transaksi> findByIdForUpdate(int id) {
            return findById(id);
        }

        public Optional<com.konser.ticketing.pembayaran.model.Transaksi> findByPemesanan(int idPemesanan) {
            return data.values().stream().filter(t -> t.idPemesanan() == idPemesanan).findFirst();
        }

        public Optional<com.konser.ticketing.pembayaran.model.Transaksi> findByReferensi(String ref) {
            if (pembayaran == null) return Optional.empty();
            return pembayaran.findByReferensi(ref).flatMap(p -> findByPemesanan(p.idPemesanan()));
        }

        public void tandai(int id, StatusTransaksi status, String alasan, SumberFinalisasi sumber,
                           Integer idAdmin, String catatan, LocalDateTime finalizedAt) {
            com.konser.ticketing.pembayaran.model.Transaksi t = data.get(id);
            data.put(id, new com.konser.ticketing.pembayaran.model.Transaksi(id, t.idPemesanan(), t.tanggal(),
                    status, alasan, sumber, idAdmin, catatan, finalizedAt));
        }
    }

    public static class ETicket implements ETicketRepository {
        public final List<String> kode = new ArrayList<>();
        public final List<int[]> pasangan = new ArrayList<>();     // {idTransaksi, idKursi}
        public final Map<Integer, List<String>> perTransaksi = new LinkedHashMap<>();
        public final Map<Integer, Integer> pemesananDariTransaksi = new LinkedHashMap<>();

        public void insert(int idTransaksi, int idKursi, String kodeTiket, LocalDateTime terbit) {
            kode.add(kodeTiket);
            pasangan.add(new int[]{idTransaksi, idKursi});
            perTransaksi.computeIfAbsent(idTransaksi, k -> new ArrayList<>()).add(kodeTiket);
        }

        public List<String> kodeByPemesanan(int idPemesanan) {
            List<String> hasil = new ArrayList<>();
            for (var e : perTransaksi.entrySet()) {
                if (pemesananDariTransaksi.getOrDefault(e.getKey(), e.getKey()) == idPemesanan) hasil.addAll(e.getValue());
            }
            return hasil;
        }
    }
}
