package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransaksiFinalisasiTest extends PembayaranTestBase {

    int idPesanan;
    int idTrx;

    @BeforeEach
    void siapkan() {
        rakit();
        idPesanan = pemesanan.buat(1, 10, List.of(1, 2), null).idPemesanan();
        pembayaranTx.mulai(1, idPesanan, "QRIS");
        idTrx = transaksiRepo.findByPemesanan(idPesanan).get().idTransaksi();
    }

    StatusTransaksi statusTrx() { return transaksiRepo.data.get(idTrx).status(); }

    HasilFinalisasi gateway(StatusTransaksi hasil) {
        return transaksiService.finalisasi(idTrx, hasil, SumberFinalisasi.GATEWAY, null, null);
    }

    @Test
    void suksesMenjualKursiMembayarPesananDanMenerbitkanSatuTiketPerKursi() {
        assertEquals(HasilFinalisasi.DIPROSES, gateway(StatusTransaksi.SUKSES));
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
        assertEquals(StatusBayar.SUKSES, pembayaranRepo.findByPemesanan(idPesanan).get().status());
        assertNotNull(pembayaranRepo.findByPemesanan(idPesanan).get().paidAt());
        assertEquals(StatusKursi.TERJUAL, kursiRepo.data.get(1).status());
        assertEquals(StatusKursi.TERJUAL, kursiRepo.data.get(2).status());
        assertNull(kursiRepo.data.get(1).lockedUntil());
        assertEquals(2, eTicketRepo.kode.size());
        assertEquals(2, new HashSet<>(eTicketRepo.kode).size());
    }

    @Test
    void callbackSuksesDuplikatTidakMenerbitkanTiketGanda() {
        gateway(StatusTransaksi.SUKSES);
        assertEquals(HasilFinalisasi.DIABAIKAN, gateway(StatusTransaksi.SUKSES));
        assertEquals(HasilFinalisasi.DIABAIKAN, gateway(StatusTransaksi.GAGAL));
        assertEquals(2, eTicketRepo.kode.size());
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
    }

    @Test
    void gagalMelepasKursiMembatalkanPesananDanMengembalikanKuota() {
        assertEquals(HasilFinalisasi.DIPROSES, gateway(StatusTransaksi.GAGAL));
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(idPesanan).status());
        assertEquals(StatusBayar.GAGAL, pembayaranRepo.findByPemesanan(idPesanan).get().status());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(0, eTicketRepo.kode.size());
        assertEquals(HasilFinalisasi.DIABAIKAN, gateway(StatusTransaksi.GAGAL));
    }

    @Test
    void suksesTerlambatSetelahGagalMasukPerluVerifikasiDanKursiTidakBerubah() {
        gateway(StatusTransaksi.GAGAL);
        pemesanan.buat(2, 10, List.of(1), null);                 // kursi 1 diambil orang lain
        assertEquals(HasilFinalisasi.PERLU_VERIFIKASI, gateway(StatusTransaksi.SUKSES));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());   // tidak disentuh
        assertEquals(0, eTicketRepo.kode.size());
    }

    @Test
    void perluVerifikasiTidakBisaDiubahGateway() {
        transaksiService.finalisasi(idTrx, StatusTransaksi.PERLU_VERIFIKASI, SumberFinalisasi.GATEWAY, "x", null);
        assertEquals(HasilFinalisasi.DIABAIKAN, gateway(StatusTransaksi.SUKSES));
        assertEquals(HasilFinalisasi.DIABAIKAN, gateway(StatusTransaksi.GAGAL));
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertEquals(StatusKursi.PENDING, kursiRepo.data.get(1).status());
    }

    @Test
    void adminMenyetujuiTransaksiPerluVerifikasi() {
        transaksiService.finalisasi(idTrx, StatusTransaksi.PERLU_VERIFIKASI, SumberFinalisasi.GATEWAY, "x", null);
        HasilFinalisasi h = transaksiService.finalisasi(idTrx, StatusTransaksi.SUKSES, SumberFinalisasi.ADMIN, "dicek manual", 9);
        assertEquals(HasilFinalisasi.DIPROSES, h);
        assertEquals(StatusTransaksi.SUKSES, statusTrx());
        assertEquals(SumberFinalisasi.ADMIN, transaksiRepo.data.get(idTrx).sumber());
        assertEquals(2, eTicketRepo.kode.size());
    }

    @Test
    void adminTidakBisaMengubahTransaksiYangSudahFinal() {
        gateway(StatusTransaksi.GAGAL);
        assertThrows(FinalisasiTidakDapatDilakukanException.class,
                () -> transaksiService.finalisasi(idTrx, StatusTransaksi.SUKSES, SumberFinalisasi.ADMIN, "paksa", 9));
    }

    @Test
    void adminTidakBisaMenyetujuiBilaKursiSudahDiambilOrangLain() {
        // gateway terlambat -> PV; kursi dilepas oleh scheduler lalu dipesan orang lain
        clock.maju(Duration.ofMinutes(11));
        transaksiService.finalisasiKedaluwarsa(idTrx);
        pemesanan.buat(2, 10, List.of(1, 2), null);
        gateway(StatusTransaksi.SUKSES);                          // jadi Perlu Verifikasi
        assertEquals(StatusTransaksi.PERLU_VERIFIKASI, statusTrx());
        assertThrows(FinalisasiTidakDapatDilakukanException.class,
                () -> transaksiService.finalisasi(idTrx, StatusTransaksi.SUKSES, SumberFinalisasi.ADMIN, "ok", 9));
    }

    @Test
    void adminMenolakTransaksiPerluVerifikasiMelepasKursi() {
        transaksiService.finalisasi(idTrx, StatusTransaksi.PERLU_VERIFIKASI, SumberFinalisasi.GATEWAY, "x", null);
        transaksiService.finalisasi(idTrx, StatusTransaksi.GAGAL, SumberFinalisasi.ADMIN, "tidak ada dana masuk", 9);
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
        assertEquals(StatusPesanan.DIBATALKAN, pemesananRepo.data.get(idPesanan).status());
    }

    @Test
    void kedaluwarsaHanyaBerlakuSetelahBatasWaktu() {
        assertEquals(HasilFinalisasi.DIABAIKAN, transaksiService.finalisasiKedaluwarsa(idTrx));
        assertEquals(StatusTransaksi.PENDING, statusTrx());
        clock.maju(Duration.ofMinutes(10));
        assertEquals(HasilFinalisasi.DIPROSES, transaksiService.finalisasiKedaluwarsa(idTrx));
        assertEquals(StatusTransaksi.GAGAL, statusTrx());
        assertEquals("Batas waktu pembayaran habis", transaksiRepo.data.get(idTrx).catatan());
        assertEquals(StatusKursi.TERSEDIA, kursiRepo.data.get(1).status());
    }

    @Test
    void suksesSebelumSchedulerBerjalanTetapDiterimaWalauBatasLewat() {
        clock.maju(Duration.ofMinutes(10));                       // lewat batas, scheduler belum jalan
        assertEquals(HasilFinalisasi.DIPROSES, gateway(StatusTransaksi.SUKSES));
        assertEquals(StatusPesanan.DIBAYAR, pemesananRepo.data.get(idPesanan).status());
    }

    @Test
    void alasanDipotongSeratusKarakter() {
        transaksiService.finalisasi(idTrx, StatusTransaksi.PERLU_VERIFIKASI, SumberFinalisasi.GATEWAY, "x".repeat(300), null);
        assertEquals(100, transaksiRepo.data.get(idTrx).alasanVerifikasi().length());
    }

    @Test
    void transaksiTidakAdaMelempar404() {
        assertThrows(TransaksiTidakDitemukanException.class, () -> gateway2(999));
    }

    private void gateway2(int id) {
        transaksiService.finalisasi(id, StatusTransaksi.SUKSES, SumberFinalisasi.GATEWAY, null, null);
    }

    @Test
    void kunciKursiDiambilSebelumBarisLain() {
        int sebelum = kursiRepo.panggilanKunci.size();
        gateway(StatusTransaksi.SUKSES);
        List<Integer> terakhir = kursiRepo.panggilanKunci.get(kursiRepo.panggilanKunci.size() - 1);
        assertTrue(kursiRepo.panggilanKunci.size() > sebelum);
        assertEquals(List.of(1, 2), terakhir);
    }
}
