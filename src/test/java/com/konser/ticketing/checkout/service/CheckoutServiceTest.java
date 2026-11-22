package com.konser.ticketing.checkout.service;

import com.konser.ticketing.checkout.dto.Ringkasan;
import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import com.konser.ticketing.concert.service.KonserTidakDitemukanException;
import com.konser.ticketing.concert.service.TiketTidakDitemukanException;
import com.konser.ticketing.promo.dto.PromoForm;
import com.konser.ticketing.promo.model.TipeDiskon;
import com.konser.ticketing.promo.service.FakePromoRepo;
import com.konser.ticketing.promo.service.PromoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CheckoutServiceTest {

    static class FakeKonserRepo implements KonserRepository {
        final Map<Integer, Konser> data = new HashMap<>();
        public List<KonserRingkasan> cariAktif(String q, int l, int o) { throw new UnsupportedOperationException(); }
        public int hitungAktif(String q) { throw new UnsupportedOperationException(); }
        public List<KonserRingkasan> semua(int l, int o) { throw new UnsupportedOperationException(); }
        public int hitungSemua() { throw new UnsupportedOperationException(); }
        public Optional<Konser> findById(int id) { return Optional.ofNullable(data.get(id)); }
        public int insert(Konser k) { throw new UnsupportedOperationException(); }
        public void update(Konser k) { throw new UnsupportedOperationException(); }
        public void ubahStatus(int id, StatusKonser s) { throw new UnsupportedOperationException(); }
    }

    static class FakeTiketRepo implements TiketRepository {
        final Map<Integer, TiketStok> data = new HashMap<>();
        public List<TiketStok> findByKonser(int idKonser) {
            return data.values().stream().filter(s -> s.tiket().idKonser() == idKonser).toList();
        }
        public Optional<Tiket> findById(int id) { return Optional.ofNullable(data.get(id)).map(TiketStok::tiket); }
        public int insert(Tiket t) { throw new UnsupportedOperationException(); }
        public void updateKategoriHarga(int id, String k, BigDecimal h) { throw new UnsupportedOperationException(); }
        public boolean sudahDipesan(int id) { throw new UnsupportedOperationException(); }
        public void delete(int id) { throw new UnsupportedOperationException(); }
    }

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    private static final LocalDate HARI_INI = LocalDate.of(2026, 11, 22);

    private FakeKonserRepo konserRepo;
    private FakeTiketRepo tiketRepo;
    private PromoService promoService;
    private CheckoutService service;

    @BeforeEach
    void siapkan() {
        konserRepo = new FakeKonserRepo();
        tiketRepo = new FakeTiketRepo();
        promoService = new PromoService(new FakePromoRepo(), Clock.fixed(HARI_INI.atTime(9, 0).atZone(WIB).toInstant(), WIB));
        service = new CheckoutService(tiketRepo, konserRepo, promoService);
        konserRepo.data.put(1, new Konser(1, "Senja di Kaset", LocalDateTime.of(2026, 12, 5, 19, 0), "Bandung", StatusKonser.AKTIF));
        konserRepo.data.put(2, new Konser(2, "Nonaktif", LocalDateTime.of(2026, 12, 6, 19, 0), "Jakarta", StatusKonser.NONAKTIF));
        tiketRepo.data.put(10, new TiketStok(new Tiket(10, 1, "VIP", new BigDecimal("500000"), 20), 5));
        tiketRepo.data.put(11, new TiketStok(new Tiket(11, 1, "Reguler", new BigDecimal("250000"), 100), 0));
        tiketRepo.data.put(20, new TiketStok(new Tiket(20, 2, "VIP", new BigDecimal("100000"), 10), 10));
    }

    private void buatPromo(String kode, TipeDiskon t, String nilai, LocalDate mulai, LocalDate sampai) {
        PromoForm f = new PromoForm();
        f.setKode(kode); f.setTipe(t); f.setNilai(new BigDecimal(nilai));
        f.setBerlakuMulai(mulai); f.setBerlakuSampai(sampai);
        promoService.buat(f);
    }

    @Test
    void ringkasanTanpaPromoSubtotalSamaDenganTotal() {
        Ringkasan r = service.ringkasan(10, 2, null);
        assertEquals("Rp 1.000.000", r.subtotal());
        assertEquals("Rp 0", r.potongan());
        assertEquals("Rp 1.000.000", r.total());
        assertFalse(r.promoDipakai());
        assertNull(r.pesanPromo());
    }

    @Test
    void ringkasanDenganPromoPersen() {
        buatPromo("AMBYAR10", TipeDiskon.PERSEN, "10", HARI_INI.minusDays(1), HARI_INI.plusDays(1));
        Ringkasan r = service.ringkasan(10, 2, "ambyar10");
        assertEquals("Rp 100.000", r.potongan());
        assertEquals("Rp 900.000", r.total());
        assertTrue(r.promoDipakai());
    }

    @Test
    void promoKedaluwarsaTidakMenghentikanCheckout() {
        buatPromo("LAMA", TipeDiskon.PERSEN, "10", HARI_INI.minusDays(10), HARI_INI.minusDays(1));
        Ringkasan r = service.ringkasan(10, 2, "LAMA");
        assertEquals("Rp 1.000.000", r.total());
        assertFalse(r.promoDipakai());
        assertTrue(r.pesanPromo().contains("kedaluwarsa"));
    }

    @Test
    void potonganNominalTidakMelebihiSubtotal() {
        buatPromo("BESAR", TipeDiskon.NOMINAL, "9999999", HARI_INI, HARI_INI);
        Ringkasan r = service.ringkasan(10, 1, "BESAR");
        assertEquals("Rp 500.000", r.potongan());
        assertEquals("Rp 0", r.total());
    }

    @Test
    void jumlahKurangDariSatuDitolak() {
        assertEquals("Jumlah tiket minimal 1.",
                assertThrows(CheckoutTidakValidException.class, () -> service.ringkasan(10, 0, null)).getMessage());
        assertThrows(CheckoutTidakValidException.class, () -> service.ringkasan(10, -3, null));
    }

    @Test
    void jumlahMelebihiSisaDitolak() {
        CheckoutTidakValidException e = assertThrows(CheckoutTidakValidException.class, () -> service.ringkasan(10, 6, null));
        assertTrue(e.getMessage().contains("hanya 5"));
        assertDoesNotThrow(() -> service.ringkasan(10, 5, null));
    }

    @Test
    void kategoriHabisDitolak() {
        CheckoutTidakValidException e = assertThrows(CheckoutTidakValidException.class, () -> service.ringkasan(11, 1, null));
        assertTrue(e.getMessage().contains("habis"));
    }

    @Test
    void tiketTakAdaDanKonserNonaktifMelempar404() {
        assertThrows(TiketTidakDitemukanException.class, () -> service.ringkasan(999, 1, null));
        assertThrows(KonserTidakDitemukanException.class, () -> service.ringkasan(20, 1, null));
    }
}
