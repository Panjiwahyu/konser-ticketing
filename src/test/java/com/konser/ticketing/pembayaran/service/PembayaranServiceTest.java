package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pemesanan.service.PemesananService;
import com.konser.ticketing.pemesanan.service.PemesananTidakValidException;
import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pemesanan.service.PemesananTidakDitemukanException;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PembayaranServiceTest extends PembayaranTestBase {

    int idPesanan;

    @BeforeEach
    void siapkan() {
        rakit();
        idPesanan = pemesanan.buat(1, 10, List.of(1, 2), null).idPemesanan();   // total 1.000.000
    }

    String ref() { return pembayaranRepo.findByPemesanan(idPesanan).get().referensiGateway(); }

    String payload(String status, String nominal) {
        return CallbackPayload.bangun(ref(), status, new BigDecimal(nominal));
    }

    HasilCallback kirim(String status, String nominal) {
        String p = payload(status, nominal);
        return service.terimaCallback(p, signer.tandatangani(p));
    }

    StatusTransaksi statusTrx() { return transaksiRepo.findByPemesanan(idPesanan).get().status(); }

    // ---- mulai bayar ----

    @Test
    void mulaiMembuatPembayaranDanTransaksiPending() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(StatusTransaksi.PENDING, statusTrx());
        assertTrue(ref().startsWith("ORD-"));
    }

    @Test
    void mulaiDuaKaliTidakMembuatDataGanda() {
        service.mulai(1, idPesanan, "QRIS");
        String pertama = ref();
        service.mulai(1, idPesanan, "Virtual Account");           // metode kedua diabaikan: pembayaran sudah ada
        assertEquals(pertama, ref());
        assertEquals(1, pembayaranRepo.data.size());
        assertEquals(1, transaksiRepo.data.size());
    }

    @Test
    void metodeTidakValidDitolak() {
        assertThrows(PembayaranTidakValidException.class, () -> service.mulai(1, idPesanan, "Bitcoin"));
        assertThrows(PembayaranTidakValidException.class, () -> service.mulai(1, idPesanan, null));
        assertEquals(0, pembayaranRepo.data.size());
    }

    @Test
    void pesananMilikOrangLainDilaporkanTidakDitemukan() {
        assertThrows(PemesananTidakDitemukanException.class, () -> service.mulai(2, idPesanan, "QRIS"));
        assertEquals(0, pembayaranRepo.data.size());
    }

    @Test
    void tidakBisaBayarSetelahBatasWaktu() {
        clock.maju(Duration.ofMinutes(10));
        assertThrows(PembayaranTidakValidException.class, () -> service.mulai(1, idPesanan, "QRIS"));
        assertEquals(0, pembayaranRepo.data.size());
    }

    @Test
    void tidakBisaBayarPesananYangSudahDibatalkan() {
        pemesanan.batalkan(idPesanan, 1, false);
        assertThrows(PembayaranTidakValidException.class, () -> service.mulai(1, idPesanan, "QRIS"));
    }

    // ---- callback ----

    @Test
    void callbackSuksesDenganTandaTanganBenarMemprosesPembayaran() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(HasilCallback.DIPROSES, kirim("SUKSES", "1000000.00"));
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
        assertEquals(2, eTicketRepo.kode.size());
    }

    @Test
    void callbackDuplikatDibalasAmanTanpaEfekGanda() {
        service.mulai(1, idPesanan, "QRIS");
        kirim("SUKSES", "1000000.00");
        assertEquals(HasilCallback.DUPLIKAT, kirim("SUKSES", "1000000.00"));
        assertEquals(2, eTicketRepo.kode.size());
    }

    @Test
    void callbackGagalMelepasKursi() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(HasilCallback.DIPROSES, kirim("GAGAL", "1000000.00"));
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(idPesanan).status());
    }

    @Test
    void tandaTanganSalahTidakMenjualTiketDanMasukPerluVerifikasi() {
        service.mulai(1, idPesanan, "QRIS");
        String p = payload("SUKSES", "1000000.00");
        assertEquals(HasilCallback.PERLU_VERIFIKASI, service.terimaCallback(p, "0".repeat(64)));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals("Signature callback tidak valid", transaksiRepo.findByPemesanan(idPesanan).get().alasanVerifikasi());
        assertEquals(0, eTicketRepo.kode.size());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
    }

    @Test
    void tandaTanganKosongDianggapSalah() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(HasilCallback.PERLU_VERIFIKASI, service.terimaCallback(payload("SUKSES", "1000000.00"), null));
    }

    @Test
    void tandaTanganDariSecretLainDitolak() {
        service.mulai(1, idPesanan, "QRIS");
        String p = payload("SUKSES", "1000000.00");
        String palsu = new GatewaySigner("secret-penyerang").tandatangani(p);
        assertEquals(HasilCallback.PERLU_VERIFIKASI, service.terimaCallback(p, palsu));
    }

    @Test
    void nominalTidakSesuaiMasukPerluVerifikasi() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(HasilCallback.PERLU_VERIFIKASI, kirim("SUKSES", "1.00"));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals("Nominal pembayaran tidak sesuai", transaksiRepo.findByPemesanan(idPesanan).get().alasanVerifikasi());
        assertEquals(0, eTicketRepo.kode.size());
    }

    @Test
    void statusTidakDikenalMasukPerluVerifikasi() {
        service.mulai(1, idPesanan, "QRIS");
        assertEquals(HasilCallback.PERLU_VERIFIKASI, kirim("ENTAH", "1000000.00"));
    }

    @Test
    void referensiTidakDikenalDiabaikan() {
        service.mulai(1, idPesanan, "QRIS");
        String p = CallbackPayload.bangun("ORD-TIDAK-ADA", "SUKSES", new BigDecimal("1000000.00"));
        assertEquals(HasilCallback.TIDAK_DIKENAL, service.terimaCallback(p, signer.tandatangani(p)));
        assertEquals(StatusTransaksi.PENDING, statusTrx());
    }

    @Test
    void isiTanpaReferensiDitolak() {
        assertThrows(PayloadTidakValidException.class, () -> service.terimaCallback("sampah", "x"));
        assertThrows(PayloadTidakValidException.class, () -> service.terimaCallback(null, null));
        assertThrows(PayloadTidakValidException.class, () -> service.terimaCallback("status=SUKSES", "x"));
    }

    @Test
    void callbackSuksesSetelahKedaluwarsaMasukPerluVerifikasi() {
        service.mulai(1, idPesanan, "QRIS");
        clock.maju(Duration.ofMinutes(10));
        int idTrx = transaksiRepo.findByPemesanan(idPesanan).get().idTransaksi();
        transaksiService.finalisasiKedaluwarsa(idTrx);
        assertEquals(HasilCallback.PERLU_VERIFIKASI, kirim("SUKSES", "1000000.00"));
        assertEquals(0, eTicketRepo.kode.size());
    }

    // ---- scheduler dan pembatalan ketika sudah ada pembayaran ----

    @Test
    void schedulerMengakhiriTransaksiPendingLewatFinalisasi() {
        service.mulai(1, idPesanan, "QRIS");
        PemesananService ps = new PemesananService(pemesanan, kursiRepo, transaksiRepo, transaksiService, clock);
        assertEquals(0, ps.lepasKedaluwarsa());
        clock.maju(Duration.ofMinutes(10));
        assertEquals(1, ps.lepasKedaluwarsa());
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals(StatusBayar.GAGAL, pembayaranRepo.findByPemesanan(idPesanan).get().status());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(idPesanan).status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
    }

    @Test
    void schedulerTidakMenyentuhTransaksiPerluVerifikasi() {
        service.mulai(1, idPesanan, "QRIS");
        kirim("SUKSES", "1.00");                                  // nominal salah -> Perlu Verifikasi
        PemesananService ps = new PemesananService(pemesanan, kursiRepo, transaksiRepo, transaksiService, clock);
        clock.maju(Duration.ofMinutes(30));
        // pada database sungguhan kueri kedaluwarsa sudah menyaring baris ini; di sini jalur layanan juga melewatinya
        assertEquals(0, ps.lepasKedaluwarsa());
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
    }

    @Test
    void pelangganTidakBisaMembatalkanSetelahMasukProsesPembayaran() {
        service.mulai(1, idPesanan, "QRIS");
        assertThrows(PemesananTidakValidException.class, () -> pemesanan.batalkan(idPesanan, 1, false));
        assertEquals(StatusPesanan.MENUNGGU_PEMBAYARAN, pemesananRepo.data.get(idPesanan).status());
    }

    @Test
    void pelangganBisaMembatalkanBilaBelumMemulaiPembayaran() {
        assertTrue(pemesanan.batalkan(idPesanan, 1, false));
    }

    // ---- penanda tangan ----

    @Test
    void signerMenghasilkanHmacSha256HexYangStabil() {
        GatewaySigner s = new GatewaySigner("key");
        // nilai acuan: HMAC-SHA256("key", "The quick brown fox jumps over the lazy dog")
        assertEquals("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8",
                s.tandatangani("The quick brown fox jumps over the lazy dog"));
        assertTrue(s.valid("abc", s.tandatangani("abc")));
        assertFalse(s.valid("abd", s.tandatangani("abc")));
    }

    @Test
    void payloadBolakBalikDenganKarakterKhusus() {
        String p = CallbackPayload.bangun("ORD&1=2", "SUKSES", new BigDecimal("10.50"));
        assertEquals("ORD&1=2", CallbackPayload.urai(p).get("referensi"));
        assertEquals("10.50", CallbackPayload.urai(p).get("nominal"));
    }

    @Test
    void milikUserMenolakReferensiOrangLain() {
        service.mulai(1, idPesanan, "QRIS");
        assertNotNull(service.milikUser(1, ref()));
        assertThrows(PemesananTidakDitemukanException.class, () -> service.milikUser(2, ref()));
    }
}
