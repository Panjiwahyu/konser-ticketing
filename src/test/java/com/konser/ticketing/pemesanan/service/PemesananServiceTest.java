package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.pembayaran.service.FakePembayaranRepos;
import com.konser.ticketing.pembayaran.service.GeneratorKode;
import com.konser.ticketing.pembayaran.service.TransaksiFinalisasi;
import com.konser.ticketing.pembayaran.service.TransaksiService;
import com.konser.ticketing.pemesanan.dto.HasilPemesanan;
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
import org.springframework.dao.DeadlockLoserDataAccessException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PemesananServiceTest {

    static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

    /** Transaksi palsu: gagal deadlock sebanyak yang diminta, lalu berhasil. */
    static class TransaksiRewel extends PemesananTransaksi {
        int gagalSisa;
        int panggilan = 0;

        TransaksiRewel(MutableClock clock, int gagal) {
            super(null, null, null, null, null, null, clock, 10, 6);
            this.gagalSisa = gagal;
        }

        @Override
        public HasilPemesanan buat(int idUser, int idTiket, List<Integer> idKursi, String kodePromo) {
            panggilan++;
            if (gagalSisa-- > 0) throw new DeadlockLoserDataAccessException("deadlock", null);
            return new HasilPemesanan(42, false, null);
        }
    }

    MutableClock clock;

    @BeforeEach
    void siapkan() {
        clock = new MutableClock(LocalDateTime.of(2026, 11, 22, 10, 0).atZone(WIB).toInstant(), WIB);
    }

    @Test
    void deadlockDiulangLaluBerhasil() {
        TransaksiRewel tx = new TransaksiRewel(clock, 2);
        PemesananService s = new PemesananService(tx, null, null, null, clock);
        assertEquals(42, s.buatPesanan(1, 10, List.of(1), null).idPemesanan());
        assertEquals(3, tx.panggilan); // 1 percobaan awal + 2 ulang
    }

    @Test
    void deadlockTerusMenerusDiteruskanSetelahDuaKaliUlang() {
        TransaksiRewel tx = new TransaksiRewel(clock, 99);
        PemesananService s = new PemesananService(tx, null, null, null, clock);
        assertThrows(DeadlockLoserDataAccessException.class, () -> s.buatPesanan(1, 10, List.of(1), null));
        assertEquals(3, tx.panggilan);
    }

    @Test
    void galatBisnisTidakDiulang() {
        class Menolak extends TransaksiRewel {
            Menolak() { super(clock, 0); }
            @Override public HasilPemesanan buat(int u, int t, List<Integer> k, String p) {
                panggilan++;
                throw new KursiTidakTersediaException(List.of("001"));
            }
        }
        Menolak tx = new Menolak();
        PemesananService s = new PemesananService(tx, null, null, null, clock);
        assertThrows(KursiTidakTersediaException.class, () -> s.buatPesanan(1, 10, List.of(1), null));
        assertEquals(1, tx.panggilan);
    }

    // ---- scheduler: uji dengan repository palsu dan jam yang bisa dimajukan ----

    FakePemesananRepos.PemesananRepos pemesananRepo;
    FakePemesananRepos.Kursi kursiRepo;
    FakePromoRepo promoRepo;
    PemesananTransaksi tx;
    PemesananService service;
    TransaksiService transaksiService;
    FakePembayaranRepos.Transaksi transaksiRepo = new FakePembayaranRepos.Transaksi();
    FakePembayaranRepos.Pembayaran pembayaranRepo = new FakePembayaranRepos.Pembayaran();
    FakePembayaranRepos.ETicket eTicketRepo = new FakePembayaranRepos.ETicket();

    private void siapkanDenganData() {
        pemesananRepo = new FakePemesananRepos.PemesananRepos();
        kursiRepo = new FakePemesananRepos.Kursi(pemesananRepo);
        promoRepo = new FakePromoRepo();
        FakeKonserRepo konserRepo = new FakeKonserRepo();
        FakeTiketRepo tiketRepo = new FakeTiketRepo();
        PromoService promo = new PromoService(promoRepo, clock);
        konserRepo.data.put(1, new Konser(1, "Senja", LocalDateTime.of(2026, 12, 5, 19, 0), "Bandung", StatusKonser.AKTIF));
        tiketRepo.data.put(10, new Tiket(10, 1, "VIP", new BigDecimal("500000.00"), 10));
        for (int i = 1; i <= 6; i++) kursiRepo.tambah(i, 10, String.format("%03d", i));
        tx = new PemesananTransaksi(pemesananRepo, kursiRepo, tiketRepo, konserRepo, promo, transaksiRepo, clock, 10, 6);
        transaksiService = new TransaksiService(new TransaksiFinalisasi(transaksiRepo, pembayaranRepo, pemesananRepo,
                kursiRepo, eTicketRepo, promo, new GeneratorKode(), clock));
        service = new PemesananService(tx, kursiRepo, transaksiRepo, transaksiService, clock);
    }

    @Test
    void schedulerHanyaMelepasPesananYangSudahLewatBatas() {
        siapkanDenganData();
        int a = tx.buat(1, 10, List.of(1, 2), null).idPemesanan();
        clock.maju(Duration.ofMinutes(5));
        int b = tx.buat(2, 10, List.of(3), null).idPemesanan();

        clock.maju(Duration.ofMinutes(4));                 // a: 9 menit, b: 4 menit
        assertEquals(0, service.lepasKedaluwarsa());

        clock.maju(Duration.ofMinutes(1));                 // a: 10 menit, b: 5 menit
        assertEquals(1, service.lepasKedaluwarsa());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(a).status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(2).status());
        assertEquals(StatusPesanan.MENUNGGU_PEMBAYARAN, pemesananRepo.data.get(b).status());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(3).status());

        assertEquals(0, service.lepasKedaluwarsa());       // dijalankan lagi: tidak ada yang berubah

        clock.maju(Duration.ofMinutes(5));
        assertEquals(1, service.lepasKedaluwarsa());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(b).status());
    }

    @Test
    void schedulerTidakMenyentuhPesananYangSudahDibayar() {
        siapkanDenganData();
        int id = tx.buat(1, 10, List.of(1), null).idPemesanan();
        pemesananRepo.ubahStatus(id, StatusPesanan.DIBAYAR);
        kursiRepo.data.put(1, new com.konser.ticketing.pemesanan.model.KursiBaris(1, 10, "001", StatusKursi.TERJUAL, null));
        clock.maju(Duration.ofHours(1));
        assertEquals(0, service.lepasKedaluwarsa());
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(id).status());
        assertEquals(StatusKursi.TERJUAL, kursiRepo.data.get(1).status());
    }

    @Test
    void kedaluwarsaMengembalikanKuotaPromoDanKursiBisaDipesanLagi() {
        siapkanDenganData();
        PromoForm f = new PromoForm();
        f.setKode("SATU"); f.setTipe(TipeDiskon.NOMINAL); f.setNilai(new BigDecimal("50000"));
        f.setBerlakuMulai(LocalDate.of(2026, 11, 1)); f.setBerlakuSampai(LocalDate.of(2026, 12, 31));
        f.setKuota(1);
        new PromoService(promoRepo, clock).buat(f);

        tx.buat(1, 10, List.of(1), "SATU");
        assertEquals(0, promoRepo.findByKode("SATU").get().kuota().intValue());
        clock.maju(Duration.ofMinutes(10));
        assertEquals(1, service.lepasKedaluwarsa());
        assertEquals(1, promoRepo.findByKode("SATU").get().kuota().intValue());
        assertDoesNotThrow(() -> tx.buat(2, 10, List.of(1), "SATU"));
    }
}
