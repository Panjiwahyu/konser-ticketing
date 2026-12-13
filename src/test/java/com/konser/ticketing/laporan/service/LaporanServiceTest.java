package com.konser.ticketing.laporan.service;

import com.konser.ticketing.laporan.dto.DasborTampil;
import com.konser.ticketing.laporan.dto.LaporanTampil;
import com.konser.ticketing.laporan.model.BarisPenjualan;
import com.konser.ticketing.laporan.model.KonserPilihan;
import com.konser.ticketing.laporan.repository.LaporanRepository;
import com.konser.ticketing.laporan.service.LaporanService.Periode;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.testsupport.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LaporanServiceTest {

    static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

    /** Mencatat rentang waktu yang diminta, dan menyaring baris sesuai rentang itu. */
    static class FakeLaporan implements LaporanRepository {
        final List<LocalDateTime[]> rentang = new ArrayList<>();
        final List<Integer> saringanKonser = new ArrayList<>();
        final List<Object[]> dicatat = new ArrayList<>();
        List<KonserPilihan> konser = List.of(new KonserPilihan(1, "Senja"), new KonserPilihan(2, "Fajar"));
        List<BarisPenjualan> baris = List.of();
        int perluVerifikasi;
        int pending;

        public List<BarisPenjualan> penjualan(LocalDateTime dari, LocalDateTime sampai, Integer idKonser) {
            rentang.add(new LocalDateTime[]{dari, sampai});
            saringanKonser.add(idKonser);
            return idKonser == null ? baris : baris.stream().filter(b -> b.idKonser() == idKonser).toList();
        }

        public List<KonserPilihan> daftarKonser() {
            return konser;
        }

        public void catatLaporan(int idAdmin, LocalDate tanggal, LocalDate mulai, LocalDate akhir, BigDecimal total) {
            dicatat.add(new Object[]{idAdmin, tanggal, mulai, akhir, total});
        }

        public int jumlahTransaksi(StatusTransaksi s) {
            return s == StatusTransaksi.PERLU_VERIFIKASI ? perluVerifikasi : s == StatusTransaksi.PENDING ? pending : 0;
        }
    }

    FakeLaporan repo;
    LaporanService service;

    @BeforeEach
    void siapkan() {
        repo = new FakeLaporan();
        // Senin, 23 November 2026
        service = new LaporanService(repo, new MutableClock(LocalDateTime.of(2026, 11, 23, 9, 0).atZone(WIB).toInstant(), WIB));
    }

    static BarisPenjualan b(int id, String konser, String kategori, int pesanan, int tiket, String uang) {
        return new BarisPenjualan(id, konser, kategori, pesanan, tiket, new BigDecimal(uang));
    }

    @Test
    void periodeAwalAdalahAwalBulanSampaiHariIni() {
        Periode p = service.periodeAwal();
        assertEquals(LocalDate.of(2026, 11, 1), p.mulai());
        assertEquals(LocalDate.of(2026, 11, 23), p.akhir());
        assertEquals(p, service.periode(null, ""));
        assertEquals(p, service.periode("  ", null));
    }

    @Test
    void tanggalMulaiBolehSamaDenganTanggalAkhir() {
        Periode p = service.periode("2026-11-10", "2026-11-10");
        assertEquals(LocalDate.of(2026, 11, 10), p.mulai());
        assertEquals(LocalDate.of(2026, 11, 10), p.akhir());
    }

    @Test
    void tanggalMulaiSetelahTanggalAkhirDitolak() {
        PeriodeTidakValidException e = assertThrows(PeriodeTidakValidException.class,
                () -> service.periode("2026-11-11", "2026-11-10"));
        assertEquals("Tanggal mulai tidak boleh setelah tanggal akhir.", e.getMessage());
    }

    @Test
    void isianKosongSebelahDipakaiBersamaBawaan() {
        assertEquals(new Periode(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 23)), service.periode("2026-11-05", ""));
        assertThrows(PeriodeTidakValidException.class, () -> service.periode("2026-12-01", ""));   // mulai > hari ini
    }

    @Test
    void formatTanggalSalahDitolak() {
        assertThrows(PeriodeTidakValidException.class, () -> service.periode("10-11-2026", "2026-11-20"));
        assertThrows(PeriodeTidakValidException.class, () -> service.periode("2026-11-01", "bukan tanggal"));
        assertThrows(PeriodeTidakValidException.class, () -> service.periode("2026-02-30", "2026-03-01"));
    }

    @Test
    void laporanMeminta00Sampai24JamDenganBatasAkhirEksklusif() {
        service.laporan(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)), null);
        LocalDateTime[] r = repo.rentang.get(0);
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), r[0]);
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), r[1]);     // 30 Nov 23.59 masih termasuk
    }

    @Test
    void laporanMenjumlahkanBarisDanMemformatRupiah() {
        repo.baris = List.of(b(1, "Senja", "VIP", 2, 3, "1500000.00"), b(1, "Senja", "Reguler", 1, 1, "250000.00"),
                b(2, "Fajar", "VIP", 1, 2, "1000000.00"));
        LaporanTampil l = service.laporan(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23)), null);
        assertEquals(3, l.baris().size());
        assertEquals(4, l.totalPesanan());
        assertEquals(6, l.totalTiket());
        assertEquals("Rp 2.750.000", l.totalPendapatan());
        assertEquals("Rp 1.500.000", l.baris().get(0).pendapatan());
        assertEquals("1 November 2026", l.mulai());
        assertFalse(l.kosong());
    }

    @Test
    void laporanKosongBilaTidakAdaPenjualan() {
        LaporanTampil l = service.laporan(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2)), null);
        assertTrue(l.kosong());
        assertEquals(0, l.totalPesanan());
        assertEquals("Rp 0", l.totalPendapatan());
    }

    @Test
    void dasborMemakaiBulanBerjalanDanSeluruhWaktu() {
        repo.baris = List.of(b(1, "Senja", "VIP", 1, 2, "1000000.00"));
        DasborTampil d = service.dasbor();
        LocalDateTime[] bulanIni = repo.rentang.get(0);
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), bulanIni[0]);
        assertEquals(LocalDateTime.of(2026, 11, 24, 0, 0), bulanIni[1]);
        assertEquals("November 2026", d.namaBulan());
        assertEquals("Rp 1.000.000", d.pendapatanBulanIni());
        assertEquals(2, d.tiketSemua());
    }

    @Test
    void dasborMenampilkanAntreanVerifikasiDanMenungguPembayaran() {
        repo.perluVerifikasi = 3;
        repo.pending = 5;
        DasborTampil d = service.dasbor();
        assertEquals(3, d.perluVerifikasi());
        assertEquals(5, d.menungguPembayaran());
        assertTrue(d.konserTeratas().isEmpty());
    }

    @Test
    void konserTeratasDigabungPerKonserDiurutkanPendapatanDanDibatasiLima() {
        List<BarisPenjualan> baris = new ArrayList<>();
        baris.add(b(1, "Senja", "VIP", 1, 1, "100000.00"));
        baris.add(b(1, "Senja", "Reguler", 1, 2, "900000.00"));          // Senja total 1.000.000
        baris.add(b(2, "Fajar", "VIP", 1, 1, "400000.00"));
        for (int i = 3; i <= 8; i++) baris.add(b(i, "K" + i, "VIP", 1, 1, i + "00.00"));
        repo.baris = baris;
        DasborTampil d = service.dasbor();
        assertEquals(5, d.konserTeratas().size());
        assertEquals("Senja", d.konserTeratas().get(0).konser());
        assertEquals(3, d.konserTeratas().get(0).tiket());
        assertEquals("Rp 1.000.000", d.konserTeratas().get(0).pendapatan());
        assertEquals("Fajar", d.konserTeratas().get(1).konser());
    }

    @Test
    void saringanKonserDiteruskanKeRepositoryDanLabelnyaTampil() {
        repo.baris = List.of(b(1, "Senja", "VIP", 2, 3, "1500000.00"), b(2, "Fajar", "VIP", 1, 2, "1000000.00"));
        Periode p = new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23));
        LaporanTampil semua = service.laporan(p, null);
        LaporanTampil fajar = service.laporan(p, 2);
        assertEquals("Semua konser", semua.konser());
        assertEquals(2, semua.baris().size());
        assertEquals("Fajar", fajar.konser());
        assertEquals(1, fajar.baris().size());
        assertEquals("Rp 1.000.000", fajar.totalPendapatan());
        assertEquals(2, repo.saringanKonser.get(1));
        assertEquals("Konser tidak dikenal", service.laporan(p, 99).konser());
        assertTrue(service.laporan(p, 99).kosong());
    }

    @Test
    void buatLaporanMencatatAdminPeriodeDanTotal() {
        repo.baris = List.of(b(1, "Senja", "VIP", 2, 3, "1500000.00"), b(1, "Senja", "Reguler", 1, 1, "250000.00"));
        Periode p = new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23));
        LaporanTampil l = service.buatLaporan(7, p, null);
        assertEquals("Rp 1.750.000", l.totalPendapatan());
        assertEquals(1, repo.dicatat.size());
        Object[] c = repo.dicatat.get(0);
        assertEquals(7, c[0]);
        assertEquals(LocalDate.of(2026, 11, 23), c[1]);        // tanggal pembuatan = hari ini
        assertEquals(p.mulai(), c[2]);
        assertEquals(p.akhir(), c[3]);
        assertEquals(0, new BigDecimal("1750000").compareTo((BigDecimal) c[4]));
    }

    @Test
    void laporanTanpaCatatTidakMenulisKeTabelLaporan() {
        service.laporan(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2)), null);
        assertTrue(repo.dicatat.isEmpty());
    }

    @Test
    void namaFileCsvMemuatPeriode() {
        assertEquals("laporan-penjualan-2026-11-01_2026-11-23.csv",
                service.namaFileCsv(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23))));
    }

    @Test
    void csvMemakaiSaringanKonser() {
        repo.baris = List.of(b(1, "Senja", "VIP", 2, 3, "1500000.00"), b(2, "Fajar", "VIP", 1, 2, "1000000.00"));
        String isi = new String(service.csv(new Periode(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23)), 2),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(isi.contains("Fajar;VIP;1;2;1000000"));
        assertFalse(isi.contains("Senja"));
    }
}
