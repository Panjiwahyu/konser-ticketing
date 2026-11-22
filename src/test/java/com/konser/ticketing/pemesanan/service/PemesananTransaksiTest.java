package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.service.KonserTidakDitemukanException;
import com.konser.ticketing.concert.service.TiketTidakDitemukanException;
import com.konser.ticketing.pembayaran.service.FakePembayaranRepos;
import com.konser.ticketing.pemesanan.dto.HasilPemesanan;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.promo.dto.PromoForm;
import com.konser.ticketing.promo.model.TipeDiskon;
import com.konser.ticketing.promo.service.FakePromoRepo;
import com.konser.ticketing.promo.service.PromoService;
import com.konser.ticketing.testsupport.FakeKonserRepo;
import com.konser.ticketing.testsupport.FakeTiketRepo;
import com.konser.ticketing.testsupport.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PemesananTransaksiTest {

    static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    static final LocalDateTime AWAL = LocalDateTime.of(2026, 11, 22, 10, 0);

    FakePemesananRepos.PemesananRepos pemesananRepo;
    FakePemesananRepos.Kursi kursiRepo;
    FakeTiketRepo tiketRepo;
    FakeKonserRepo konserRepo;
    FakePromoRepo promoRepo;
    PromoService promoService;
    FakePembayaranRepos.Transaksi transaksiRepo = new FakePembayaranRepos.Transaksi();
    MutableClock clock;
    PemesananTransaksi tx;

    @BeforeEach
    void siapkan() {
        clock = new MutableClock(AWAL.atZone(WIB).toInstant(), WIB);
        pemesananRepo = new FakePemesananRepos.PemesananRepos();
        kursiRepo = new FakePemesananRepos.Kursi(pemesananRepo);
        tiketRepo = new FakeTiketRepo();
        konserRepo = new FakeKonserRepo();
        promoRepo = new FakePromoRepo();
        promoService = new PromoService(promoRepo, clock);
        tx = new PemesananTransaksi(pemesananRepo, kursiRepo, tiketRepo, konserRepo, promoService, transaksiRepo, clock, 10, 6);

        konserRepo.data.put(1, new Konser(1, "Senja", LocalDateTime.of(2026, 12, 5, 19, 0), "Bandung", StatusKonser.AKTIF));
        konserRepo.data.put(2, new Konser(2, "Nonaktif", LocalDateTime.of(2026, 12, 6, 19, 0), "Jakarta", StatusKonser.NONAKTIF));
        konserRepo.data.put(3, new Konser(3, "Lampau", LocalDateTime.of(2026, 11, 1, 19, 0), "Jakarta", StatusKonser.AKTIF));
        tiketRepo.data.put(10, new Tiket(10, 1, "VIP", new BigDecimal("500000.00"), 10));
        tiketRepo.data.put(11, new Tiket(11, 2, "VIP", new BigDecimal("100000.00"), 10));
        tiketRepo.data.put(12, new Tiket(12, 3, "VIP", new BigDecimal("100000.00"), 10));
        for (int i = 1; i <= 8; i++) kursiRepo.tambah(i, 10, String.format("%03d", i));
        kursiRepo.tambah(20, 11, "001");
        kursiRepo.tambah(30, 12, "001");
    }

    private void buatPromo(String kode, TipeDiskon tipe, String nilai, Integer kuota) {
        PromoForm f = new PromoForm();
        f.setKode(kode); f.setTipe(tipe); f.setNilai(new BigDecimal(nilai));
        f.setBerlakuMulai(LocalDate.of(2026, 11, 1)); f.setBerlakuSampai(LocalDate.of(2026, 12, 31));
        f.setKuota(kuota);
        promoService.buat(f);
    }

    @Test
    void pemesananBerhasilMengunciKursiDanMenghitungHarga() {
        HasilPemesanan h = tx.buat(7, 10, List.of(1, 2), null);
        Pemesanan p = pemesananRepo.data.get(h.idPemesanan());
        assertEquals(StatusPesanan.MENUNGGU_PEMBAYARAN, p.status());
        assertEquals(7, p.idUser());
        assertEquals(2, p.jumlah());
        assertEquals(new BigDecimal("1000000.00"), p.subtotal());
        assertEquals(new BigDecimal("1000000.00"), p.total());
        assertNull(p.idPromo());
        assertFalse(h.promoDipakai());
        for (int id : List.of(1, 2)) {
            assertEquals(StatusKursi.PENDING, kursiRepo.data.get(id).status());
            assertEquals(AWAL.plusMinutes(10), kursiRepo.data.get(id).lockedUntil());
        }
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(3).status());
        assertEquals(List.of(1, 2), pemesananRepo.detail.get(h.idPemesanan()));
    }

    @Test
    void kursiDikunciDenganUrutanIdNaikWalauDimintaTerbalikDanGanda() {
        tx.buat(7, 10, Arrays.asList(5, 3, 3, 1, null), null);
        assertEquals(List.of(List.of(1, 3, 5)), kursiRepo.panggilanKunci);
    }

    @Test
    void kursiYangSudahPendingDitolakTanpaEfekSamping() {
        tx.buat(7, 10, List.of(2), null);
        buatPromo("HEMAT", TipeDiskon.NOMINAL, "50000", 1);
        int pesananSebelum = pemesananRepo.data.size();

        KursiTidakTersediaException e = assertThrows(KursiTidakTersediaException.class,
                () -> tx.buat(8, 10, List.of(1, 2), "HEMAT"));
        assertTrue(e.getMessage().contains("002"));
        assertEquals(pesananSebelum, pemesananRepo.data.size());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(1, promoRepo.findByKode("HEMAT").get().kuota().intValue()); // kuota promo tidak terpakai
    }

    @Test
    void kursiTerjualDitolak() {
        kursiRepo.data.put(1, new com.konser.ticketing.pemesanan.model.KursiBaris(1, 10, "001", StatusKursi.TERJUAL, null));
        assertThrows(KursiTidakTersediaException.class, () -> tx.buat(7, 10, List.of(1), null));
    }

    @Test
    void masukanTidakValidDitolak() {
        assertEquals("Pilih minimal satu kursi.",
                assertThrows(PemesananTidakValidException.class, () -> tx.buat(7, 10, List.of(), null)).getMessage());
        assertThrows(PemesananTidakValidException.class, () -> tx.buat(7, 10, null, null));
        assertTrue(assertThrows(PemesananTidakValidException.class,
                () -> tx.buat(7, 10, List.of(1, 2, 3, 4, 5, 6, 7), null)).getMessage().contains("Maksimal 6"));
        assertDoesNotThrow(() -> tx.buat(7, 10, List.of(1, 2, 3, 4, 5, 6), null));
    }

    @Test
    void kursiMilikTiketLainAtauTidakAdaDitolak() {
        assertThrows(PemesananTidakValidException.class, () -> tx.buat(7, 10, List.of(20), null)); // tiket 11
        assertThrows(PemesananTidakValidException.class, () -> tx.buat(7, 10, List.of(1, 999), null));
        assertEquals(0, pemesananRepo.data.size());
    }

    @Test
    void tiketTakAdaKonserNonaktifDanKonserLampauDitolak() {
        assertThrows(TiketTidakDitemukanException.class, () -> tx.buat(7, 999, List.of(1), null));
        assertThrows(KonserTidakDitemukanException.class, () -> tx.buat(7, 11, List.of(20), null));
        assertThrows(PemesananTidakValidException.class, () -> tx.buat(7, 12, List.of(30), null));
    }

    @Test
    void promoDipakaiDanKuotaBerkurang() {
        buatPromo("DISKON10", TipeDiskon.PERSEN, "10", 2);
        HasilPemesanan h = tx.buat(7, 10, List.of(1, 2), "diskon10");
        Pemesanan p = pemesananRepo.data.get(h.idPemesanan());
        assertTrue(h.promoDipakai());
        assertEquals(new BigDecimal("100000.00"), p.potongan());
        assertEquals(new BigDecimal("900000.00"), p.total());
        assertNotNull(p.idPromo());
        assertEquals(1, promoRepo.findByKode("DISKON10").get().kuota().intValue());
    }

    @Test
    void kalahBalapanKuotaPromoPesananTetapDibuatTanpaPotongan() {
        buatPromo("TIPIS", TipeDiskon.NOMINAL, "50000", 1);
        // cekPromo melihat kuota masih 1, tetapi pakaiKuota keburu diambil pesanan lain
        FakePromoRepo kalah = new FakePromoRepo() {
            @Override public boolean pakaiKuota(int id) { return false; }
        };
        kalah.data.putAll(promoRepo.data);
        PemesananTransaksi tx2 = new PemesananTransaksi(pemesananRepo, kursiRepo, tiketRepo, konserRepo,
                new PromoService(kalah, clock), transaksiRepo, clock, 10, 6);

        HasilPemesanan h = tx2.buat(7, 10, List.of(1), "TIPIS");
        Pemesanan p = pemesananRepo.data.get(h.idPemesanan());
        assertFalse(h.promoDipakai());
        assertTrue(h.pesanPromo().contains("habis"));
        assertEquals(new BigDecimal("0.00"), p.potongan());
        assertNull(p.idPromo());
        assertEquals(new BigDecimal("500000.00"), p.total());
    }

    @Test
    void promoKedaluwarsaTidakMenghentikanPemesanan() {
        PromoForm f = new PromoForm();
        f.setKode("LAMA"); f.setTipe(TipeDiskon.PERSEN); f.setNilai(new BigDecimal("10"));
        f.setBerlakuMulai(LocalDate.of(2026, 10, 1)); f.setBerlakuSampai(LocalDate.of(2026, 10, 31));
        promoService.buat(f);
        HasilPemesanan h = tx.buat(7, 10, List.of(1), "LAMA");
        assertFalse(h.promoDipakai());
        assertTrue(h.pesanPromo().contains("kedaluwarsa"));
        assertEquals(new BigDecimal("500000.00"), pemesananRepo.data.get(h.idPemesanan()).total());
    }

    @Test
    void batalkanMelepasKursiMengubahStatusDanMengembalikanKuota() {
        buatPromo("DISKON10", TipeDiskon.PERSEN, "10", 2);
        int id = tx.buat(7, 10, List.of(1, 2), "DISKON10").idPemesanan();
        assertEquals(1, promoRepo.findByKode("DISKON10").get().kuota().intValue());

        assertTrue(tx.batalkan(id, 7, false));
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(id).status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertNull(kursiRepo.data.get(1).lockedUntil());
        assertEquals(2, promoRepo.findByKode("DISKON10").get().kuota().intValue());

        assertFalse(tx.batalkan(id, 7, false));                 // kedua kali: tidak melakukan apa-apa
        assertEquals(2, promoRepo.findByKode("DISKON10").get().kuota().intValue()); // kuota tidak bertambah dua kali
    }

    @Test
    void pesananOrangLainTidakBisaDibatalkan() {
        int id = tx.buat(7, 10, List.of(1), null).idPemesanan();
        assertThrows(PemesananTidakDitemukanException.class, () -> tx.batalkan(id, 8, false));
        assertThrows(PemesananTidakDitemukanException.class, () -> tx.batalkan(999, 7, false));
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
    }

    @Test
    void pesananDibayarTidakBisaDibatalkan() {
        int id = tx.buat(7, 10, List.of(1), null).idPemesanan();
        pemesananRepo.ubahStatus(id, StatusPesanan.DIBAYAR);
        assertFalse(tx.batalkan(id, 7, false));
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
    }

    @Test
    void pembatalanOtomatisHanyaBilaBatasWaktuSudahLewat() {
        int id = tx.buat(7, 10, List.of(1), null).idPemesanan();
        clock.maju(Duration.ofMinutes(9).plusSeconds(59));
        assertFalse(tx.batalkan(id, null, true));
        assertEquals(StatusPesanan.MENUNGGU_PEMBAYARAN, pemesananRepo.data.get(id).status());
        clock.maju(Duration.ofSeconds(1)); // tepat 10 menit
        assertTrue(tx.batalkan(id, null, true));
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
    }

    @Test
    void kursiYangDilepasBisaDipesanLagi() {
        int id = tx.buat(7, 10, List.of(1), null).idPemesanan();
        assertThrows(KursiTidakTersediaException.class, () -> tx.buat(8, 10, List.of(1), null));
        tx.batalkan(id, 7, false);
        assertDoesNotThrow(() -> tx.buat(8, 10, List.of(1), null));
    }
}
