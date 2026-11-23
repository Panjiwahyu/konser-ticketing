package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.gateway.StatusGateway;
import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.SimulasiPaymentGateway;
import com.konser.ticketing.verifikasi.dto.RincianVerifikasi;
import com.konser.ticketing.verifikasi.model.BarisVerifikasi;
import com.konser.ticketing.verifikasi.model.Keputusan;
import com.konser.ticketing.verifikasi.model.LogVerifikasi;
import com.konser.ticketing.verifikasi.repository.VerifikasiRepository;
import com.konser.ticketing.verifikasi.service.KeputusanSudahDiambilException;
import com.konser.ticketing.verifikasi.service.KeputusanTidakValidException;
import com.konser.ticketing.verifikasi.service.VerifikasiService;
import com.konser.ticketing.verifikasi.service.VerifikasiTx;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tes keputusan admin. Berada di paket pembayaran.service agar memakai rangkaian objek palsu yang sama
 * (PembayaranTestBase) dengan tes finalisasi.
 */
class VerifikasiAdminTest extends PembayaranTestBase {

    /** Repository verifikasi di memori, dibangun dari data transaksi/pemesanan palsu. */
    class FakeVerifikasi implements VerifikasiRepository {
        final List<LogVerifikasi> log = new ArrayList<>();
        boolean gagalMenulisLog;

        BarisVerifikasi baris(Transaksi t) {
            var p = pemesananRepo.data.get(t.idPemesanan());
            var b = pembayaranRepo.findByPemesanan(t.idPemesanan()).get();
            return new BarisVerifikasi(t.idTransaksi(), t.idPemesanan(), "Budi", "budi@x.id", "Senja", "001, 002",
                    p.jumlah(), p.total(), b.metode(), b.referensiGateway(), t.status(), t.alasanVerifikasi(),
                    p.status(), t.tanggal());
        }

        public List<BarisVerifikasi> antrean() {
            return transaksiRepo.data.values().stream()
                    .filter(t -> t.status() == StatusTransaksi.PERLU_VERIFIKASI).map(this::baris).toList();
        }

        public Optional<BarisVerifikasi> rincian(int id) {
            return Optional.ofNullable(transaksiRepo.data.get(id)).map(this::baris);
        }

        public void catatLog(int idTransaksi, int idAdmin, Keputusan k, String catatan, String sg, LocalDateTime w) {
            if (gagalMenulisLog) throw new IllegalStateException("log gagal");
            log.add(new LogVerifikasi(log.size() + 1, idTransaksi, "Admin " + idAdmin, k, catatan, sg, w));
        }

        public List<LogVerifikasi> logUntuk(int idTransaksi) {
            return log.stream().filter(l -> l.idTransaksi() == idTransaksi).toList();
        }

        public List<LogVerifikasi> terbaru(int batas) {
            return log;
        }
    }

    FakeVerifikasi repo;
    SimulasiPaymentGateway gateway;
    VerifikasiService verifikasi;
    int idPesanan;
    int idTrx;

    @BeforeEach
    void siapkan() {
        rakit();
        repo = new FakeVerifikasi();
        gateway = new SimulasiPaymentGateway();
        VerifikasiTx tx = new VerifikasiTx(finalisasi, transaksiRepo, repo, clock);
        verifikasi = new VerifikasiService(repo, transaksiRepo, tx, gateway);
        idPesanan = pemesanan.buat(1, 10, List.of(1, 2), null).idPemesanan();
        pembayaranTx.mulai(1, idPesanan, "QRIS");
        idTrx = transaksiRepo.findByPemesanan(idPesanan).get().idTransaksi();
        gateway.createPayment(ref(), new BigDecimal("1000000"), "QRIS");   // seperti halaman bayar sungguhan
    }

    String ref() { return pembayaranRepo.findByPemesanan(idPesanan).get().referensiGateway(); }

    StatusTransaksi statusTrx() { return transaksiRepo.data.get(idTrx).status(); }

    /** Callback dengan signature salah (kasus utama demo) -> Perlu Verifikasi. */
    void signatureSalah() {
        String p = CallbackPayload.bangun(ref(), "SUKSES", new BigDecimal("1000000"));
        assertEquals(HasilCallback.PERLU_VERIFIKASI, service.terimaCallback(p, "0".repeat(64)));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
    }

    @Test
    void antreanHanyaMemuatTransaksiPerluVerifikasi() {
        assertTrue(verifikasi.antrean().isEmpty());              // masih Pending
        signatureSalah();
        var a = verifikasi.antrean();
        assertEquals(1, a.size());
        assertEquals(idTrx, a.get(0).idTransaksi());
        assertEquals("Signature callback tidak valid", a.get(0).alasan());
        assertEquals("Rp 1.000.000", a.get(0).total());
    }

    @Test
    void rincianMenampilkanStatusGatewayDanBisaDiputuskan() {
        signatureSalah();
        gateway.catat(ref(), StatusGateway.SUKSES);
        RincianVerifikasi r = verifikasi.rincian(idTrx);
        assertEquals("Berhasil", r.statusGateway());
        assertEquals("b-ok", r.kelasGateway());
        assertTrue(r.bisaDiputuskan());
        assertFalse(r.pesananBatal());
        assertTrue(r.keputusan().isEmpty());
    }

    @Test
    void rincianTransaksiTidakAdaMelempar404() {
        assertThrows(TransaksiTidakDitemukanException.class, () -> verifikasi.rincian(999));
    }

    @Test
    void setujuMenerbitkanTiketMencatatLogDanMenyimpanAdmin() {
        signatureSalah();
        gateway.catat(ref(), StatusGateway.SUKSES);
        verifikasi.setujui(idTrx, 7, "  uang masuk, dicek di mutasi  ");

        Transaksi t = transaksiRepo.data.get(idTrx);
        assertEquals(StatusTransaksi.SUKSES, t.status());
        assertEquals(SumberFinalisasi.ADMIN, t.sumber());
        assertEquals(7, t.idAdmin());
        assertEquals("uang masuk, dicek di mutasi", t.catatan());
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
        assertEquals(StatusBayar.SUKSES, pembayaranRepo.findByPemesanan(idPesanan).get().status());
        assertEquals(StatusKursi.TERJUAL, kursiRepo.data.get(1).status());
        assertEquals(2, eTicketRepo.kode.size());
        assertEquals(1, repo.log.size());
        LogVerifikasi l = repo.log.get(0);
        assertEquals(Keputusan.SETUJU, l.keputusan());
        assertEquals("Berhasil", l.statusGateway());
        assertEquals(idTrx, l.idTransaksi());
        assertFalse(verifikasi.rincian(idTrx).bisaDiputuskan());
    }

    @Test
    void setujuBolehTanpaCatatan() {
        signatureSalah();
        verifikasi.setujui(idTrx, 7, "   ");
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertNull(transaksiRepo.data.get(idTrx).catatan());
        assertNull(repo.log.get(0).catatan());
    }

    @Test
    void tolakMelepasKursiMembatalkanPesananDanMencatatLog() {
        signatureSalah();
        verifikasi.tolak(idTrx, 7, "tidak ada dana masuk");
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals("tidak ada dana masuk", transaksiRepo.data.get(idTrx).catatan());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(idPesanan).status());
        assertEquals(StatusBayar.GAGAL, pembayaranRepo.findByPemesanan(idPesanan).get().status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(0, eTicketRepo.kode.size());
        assertEquals(Keputusan.TOLAK, repo.log.get(0).keputusan());
        assertEquals("Belum dibayar", repo.log.get(0).statusGateway());
    }

    @Test
    void tolakTanpaCatatanDitolakDanTidakMengubahApaPun() {
        signatureSalah();
        assertThrows(KeputusanTidakValidException.class, () -> verifikasi.tolak(idTrx, 7, null));
        assertThrows(KeputusanTidakValidException.class, () -> verifikasi.tolak(idTrx, 7, "    "));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
        assertTrue(repo.log.isEmpty());
    }

    @Test
    void catatanTerlaluPanjangDitolak() {
        signatureSalah();
        assertThrows(KeputusanTidakValidException.class, () -> verifikasi.tolak(idTrx, 7, "x".repeat(101)));
        assertThrows(KeputusanTidakValidException.class, () -> verifikasi.setujui(idTrx, 7, "x".repeat(101)));
        assertDoesNotThrow(() -> verifikasi.tolak(idTrx, 7, "x".repeat(100)));
    }

    @Test
    void adminKeduaDitolakSetelahAdminPertamaMenyetujui() {
        signatureSalah();
        verifikasi.setujui(idTrx, 7, "ok");
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.setujui(idTrx, 8, "ok juga"));
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.tolak(idTrx, 8, "batalkan"));
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertEquals(7, transaksiRepo.data.get(idTrx).idAdmin());
        assertEquals(2, eTicketRepo.kode.size());                // tidak ada tiket ganda
        assertEquals(1, repo.log.size());
    }

    @Test
    void adminKeduaDitolakSetelahAdminPertamaMenolak() {
        signatureSalah();
        verifikasi.tolak(idTrx, 7, "palsu");
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.setujui(idTrx, 8, "ok"));
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.tolak(idTrx, 8, "palsu juga"));
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals(0, eTicketRepo.kode.size());
        assertEquals(1, repo.log.size());
    }

    @Test
    void transaksiPendingTidakBisaDiputuskanAdmin() {
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.setujui(idTrx, 7, null));
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.tolak(idTrx, 7, "x"));
        assertEquals(StatusTransaksi.PENDING, statusTrx());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
        assertTrue(repo.log.isEmpty());
    }

    @Test
    void transaksiTidakAdaMelempar404SaatDiputuskan() {
        assertThrows(TransaksiTidakDitemukanException.class, () -> verifikasi.setujui(999, 7, null));
    }

    @Test
    void persetujuanGagalBilaKursiSudahDiambilOrangLainDanTransaksiTetapMenunggu() {
        clock.maju(Duration.ofMinutes(11));
        transaksiService.finalisasiKedaluwarsa(idTrx);           // Gagal, kursi dilepas
        pemesanan.buat(2, 10, List.of(1, 2), null);              // orang lain mengambil kursi
        String p = CallbackPayload.bangun(ref(), "SUKSES", new BigDecimal("1000000"));
        service.terimaCallback(p, signer.tandatangani(p));       // sukses terlambat -> Perlu Verifikasi
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertTrue(verifikasi.rincian(idTrx).pesananBatal());

        assertThrows(FinalisasiTidakDapatDilakukanException.class, () -> verifikasi.setujui(idTrx, 7, "ok"));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());   // admin masih bisa menolak
        assertTrue(repo.log.isEmpty());
        verifikasi.tolak(idTrx, 7, "kursi sudah terjual, refund manual");
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals(1, repo.log.size());
    }

    @Test
    void persetujuanSuksesTerlambatMenerbitkanTiketBilaKursiMasihKosong() {
        clock.maju(Duration.ofMinutes(11));
        transaksiService.finalisasiKedaluwarsa(idTrx);
        String p = CallbackPayload.bangun(ref(), "SUKSES", new BigDecimal("1000000"));
        service.terimaCallback(p, signer.tandatangani(p));
        verifikasi.setujui(idTrx, 7, "dana masuk");
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
        assertEquals(2, eTicketRepo.kode.size());
    }

    @Test
    void sukesTerlambatSetelahAdminMenolakMembukaKasusBaruDenganLogKedua() {
        signatureSalah();
        verifikasi.tolak(idTrx, 7, "belum ada dana");
        String p = CallbackPayload.bangun(ref(), "SUKSES", new BigDecimal("1000000"));
        service.terimaCallback(p, signer.tandatangani(p));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        verifikasi.setujui(idTrx, 8, "ternyata masuk");
        assertEquals(2, repo.logUntuk(idTrx).size());
        assertEquals(2, verifikasi.rincian(idTrx).keputusan().size());
    }
}
