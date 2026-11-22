package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pembayaran.gateway.SimulasiPaymentGateway;
import com.konser.ticketing.pemesanan.service.FakePemesananRepos;
import com.konser.ticketing.pemesanan.service.PemesananTransaksi;
import com.konser.ticketing.promo.service.FakePromoRepo;
import com.konser.ticketing.promo.service.PromoService;
import com.konser.ticketing.testsupport.FakeKonserRepo;
import com.konser.ticketing.testsupport.FakeTiketRepo;
import com.konser.ticketing.testsupport.MutableClock;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Rangkaian objek palsu yang dipakai semua tes pembayaran. */
class PembayaranTestBase {

    static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    static final LocalDateTime AWAL = LocalDateTime.of(2026, 11, 22, 10, 0);

    MutableClock clock;
    FakePemesananRepos.PemesananRepos pemesananRepo;
    FakePemesananRepos.Kursi kursiRepo;
    FakePembayaranRepos.Pembayaran pembayaranRepo;
    FakePembayaranRepos.Transaksi transaksiRepo;
    FakePembayaranRepos.ETicket eTicketRepo;
    FakePromoRepo promoRepo;
    PromoService promo;
    PemesananTransaksi pemesanan;
    PembayaranTx pembayaranTx;
    TransaksiFinalisasi finalisasi;
    TransaksiService transaksiService;
    GatewaySigner signer;
    PembayaranService service;

    void rakit() {
        clock = new MutableClock(AWAL.atZone(WIB).toInstant(), WIB);
        pemesananRepo = new FakePemesananRepos.PemesananRepos();
        kursiRepo = new FakePemesananRepos.Kursi(pemesananRepo);
        pembayaranRepo = new FakePembayaranRepos.Pembayaran();
        transaksiRepo = new FakePembayaranRepos.Transaksi();
        transaksiRepo.pembayaran = pembayaranRepo;
        eTicketRepo = new FakePembayaranRepos.ETicket();
        promoRepo = new FakePromoRepo();
        promo = new PromoService(promoRepo, clock);
        FakeKonserRepo konserRepo = new FakeKonserRepo();
        FakeTiketRepo tiketRepo = new FakeTiketRepo();
        konserRepo.data.put(1, new Konser(1, "Senja", LocalDateTime.of(2026, 12, 5, 19, 0), "Bandung", StatusKonser.AKTIF));
        tiketRepo.data.put(10, new Tiket(10, 1, "VIP", new BigDecimal("500000.00"), 10));
        for (int i = 1; i <= 6; i++) kursiRepo.tambah(i, 10, String.format("%03d", i));
        pemesanan = new PemesananTransaksi(pemesananRepo, kursiRepo, tiketRepo, konserRepo, promo, transaksiRepo, clock, 10, 6);
        GeneratorKode gen = new GeneratorKode();
        pembayaranTx = new PembayaranTx(pemesananRepo, kursiRepo, pembayaranRepo, transaksiRepo, gen, clock);
        finalisasi = new TransaksiFinalisasi(transaksiRepo, pembayaranRepo, pemesananRepo, kursiRepo, eTicketRepo, promo, gen, clock);
        transaksiService = new TransaksiService(finalisasi);
        signer = new GatewaySigner("rahasia-uji");
        service = new PembayaranService(pembayaranTx, transaksiService, new SimulasiPaymentGateway(), signer,
                pembayaranRepo, transaksiRepo, pemesananRepo);
    }
}
