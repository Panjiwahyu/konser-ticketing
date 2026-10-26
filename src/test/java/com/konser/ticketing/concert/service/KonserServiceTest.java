package com.konser.ticketing.concert.service;

import com.konser.ticketing.concert.dto.KonserForm;
import com.konser.ticketing.concert.dto.TiketForm;
import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.KursiRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class KonserServiceTest {

    // ---- repository palsu di memori ----
    static class FakeKonserRepo implements KonserRepository {
        final Map<Integer, Konser> data = new HashMap<>();
        int seq = 0;

        public List<KonserRingkasan> cariAktif(String q, int limit, int offset) { throw new UnsupportedOperationException(); }
        public int hitungAktif(String q) { throw new UnsupportedOperationException(); }
        public List<KonserRingkasan> semua(int limit, int offset) { throw new UnsupportedOperationException(); }
        public int hitungSemua() { throw new UnsupportedOperationException(); }
        public Optional<Konser> findById(int id) { return Optional.ofNullable(data.get(id)); }
        public int insert(Konser k) {
            int id = ++seq;
            data.put(id, new Konser(id, k.nama(), k.tanggal(), k.lokasi(), k.status()));
            return id;
        }
        public void update(Konser k) { throw new UnsupportedOperationException(); }
        public void ubahStatus(int id, StatusKonser s) { throw new UnsupportedOperationException(); }
    }

    static class FakeTiketRepo implements TiketRepository {
        final Map<Integer, Tiket> data = new HashMap<>();
        final List<Integer> dipesan = new ArrayList<>();
        int seq = 0;

        public List<TiketStok> findByKonser(int idKonser) { throw new UnsupportedOperationException(); }
        public Optional<Tiket> findById(int id) { return Optional.ofNullable(data.get(id)); }
        public int insert(Tiket t) {
            int id = ++seq;
            data.put(id, new Tiket(id, t.idKonser(), t.kategori(), t.harga(), t.kuota()));
            return id;
        }
        public void updateKategoriHarga(int id, String k, BigDecimal h) { throw new UnsupportedOperationException(); }
        public boolean sudahDipesan(int id) { return dipesan.contains(id); }
        public void delete(int id) { data.remove(id); }
    }

    static class FakeKursiRepo implements KursiRepository {
        final Map<Integer, Integer> jumlahPerTiket = new HashMap<>();
        public void buatKursi(int idTiket, int jumlah) { jumlahPerTiket.put(idTiket, jumlah); }
        public void hapusByTiket(int idTiket) { jumlahPerTiket.remove(idTiket); }
    }

    private FakeKonserRepo konserRepo;
    private FakeTiketRepo tiketRepo;
    private FakeKursiRepo kursiRepo;
    private KonserService service;

    @BeforeEach
    void setUp() {
        konserRepo = new FakeKonserRepo();
        tiketRepo = new FakeTiketRepo();
        kursiRepo = new FakeKursiRepo();
        Clock tetap = Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ZoneId.of("UTC"));
        service = new KonserService(konserRepo, tiketRepo, kursiRepo, tetap);
    }

    private KonserForm formKonser(LocalDateTime tanggal) {
        KonserForm f = new KonserForm();
        f.setNama("  Senja di Kaset ");
        f.setTanggal(tanggal);
        f.setLokasi("Bandung");
        return f;
    }

    private TiketForm formTiket(String kategori, int kuota) {
        TiketForm f = new TiketForm();
        f.setKategori(kategori);
        f.setHarga(new BigDecimal("250000"));
        f.setKuota(kuota);
        return f;
    }

    @Test
    void konserBaruDenganTanggalLampauDitolak() {
        assertThrows(TanggalTidakValidException.class,
                () -> service.buat(formKonser(LocalDateTime.of(2026, 10, 1, 19, 0))));
        assertTrue(konserRepo.data.isEmpty());
    }

    @Test
    void konserBaruDisimpanAktifDenganNamaDirapikan() {
        int id = service.buat(formKonser(LocalDateTime.of(2026, 12, 1, 19, 0)));
        Konser k = konserRepo.data.get(id);
        assertEquals("Senja di Kaset", k.nama());
        assertEquals(StatusKonser.AKTIF, k.status());
    }

    @Test
    void tambahTiketMembuatKursiSebanyakKuota() {
        int idKonser = service.buat(formKonser(LocalDateTime.of(2026, 12, 1, 19, 0)));
        int idTiket = service.tambahTiket(idKonser, formTiket("VIP", 30));
        assertEquals(30, kursiRepo.jumlahPerTiket.get(idTiket));
    }

    @Test
    void tambahTiketKeKonserTakAdaDitolak() {
        assertThrows(KonserTidakDitemukanException.class, () -> service.tambahTiket(99, formTiket("VIP", 10)));
    }

    @Test
    void hapusTiketYangSudahDipesanDitolak() {
        int idKonser = service.buat(formKonser(LocalDateTime.of(2026, 12, 1, 19, 0)));
        int idTiket = service.tambahTiket(idKonser, formTiket("VIP", 10));
        tiketRepo.dipesan.add(idTiket);

        assertThrows(TiketSudahDipesanException.class, () -> service.hapusTiket(idKonser, idTiket));
        assertTrue(tiketRepo.data.containsKey(idTiket));
    }

    @Test
    void hapusTiketBelumDipesanMenghapusKursiDanTiket() {
        int idKonser = service.buat(formKonser(LocalDateTime.of(2026, 12, 1, 19, 0)));
        int idTiket = service.tambahTiket(idKonser, formTiket("VIP", 10));

        service.hapusTiket(idKonser, idTiket);

        assertFalse(tiketRepo.data.containsKey(idTiket));
        assertFalse(kursiRepo.jumlahPerTiket.containsKey(idTiket));
    }

    @Test
    void detailPublikKonserNonaktifTidakDitemukan() {
        int id = service.buat(formKonser(LocalDateTime.of(2026, 12, 1, 19, 0)));
        konserRepo.data.put(id, new Konser(id, "X", LocalDateTime.of(2026, 12, 1, 19, 0), "Y", StatusKonser.NONAKTIF));
        assertThrows(KonserTidakDitemukanException.class, () -> service.detailPublik(id));
    }
}
