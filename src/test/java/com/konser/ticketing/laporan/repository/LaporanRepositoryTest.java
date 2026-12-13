package com.konser.ticketing.laporan.repository;

import com.konser.ticketing.laporan.model.BarisPenjualan;
import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.service.PembayaranService;
import com.konser.ticketing.pemesanan.service.PemesananService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Memastikan laporan hanya menghitung transaksi Sukses (bukan Gagal, Pending, atau Perlu Verifikasi) dan
 * menghormati rentang tanggal. Syarat: database "ticketing_konser_test" (lihat application-test.properties).
 */
@SpringBootTest
@ActiveProfiles({"local", "test"})
class LaporanRepositoryTest {

    @Autowired LaporanRepository laporan;
    @Autowired PemesananService pemesananService;
    @Autowired PembayaranService pembayaranService;
    @Autowired GatewaySigner signer;
    @Autowired JdbcTemplate jdbc;

    int idTiket;
    int idPelanggan;
    int nomor;

    @BeforeEach
    void siapkan() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(db != null && db.endsWith("_test"),
                "Test ini hanya boleh berjalan di database berakhiran _test, tetapi aktif: " + db);
        bersihkan();
        int idKonser = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (?, ?, 'Uji', 'aktif')",
                "Uji Laporan", Timestamp.valueOf(LocalDateTime.now().plusDays(30)));
        idTiket = sisip("INSERT INTO tiket (id_konser, kategori, harga, kuota) VALUES (?, 'VIP', 100000.00, 500)", idKonser);
        idPelanggan = sisip("INSERT INTO `user` (nama, email, password, role) VALUES ('Pembeli Uji', 'uji-lp-pembeli@test.id', 'x', 'pelanggan')");
    }

    @AfterEach
    void bersihkan() {
        jdbc.update("DELETE FROM laporan");
        jdbc.update("DELETE FROM log_verifikasi");
        jdbc.update("DELETE FROM e_ticket");
        jdbc.update("DELETE FROM transaksi");
        jdbc.update("DELETE FROM pembayaran");
        jdbc.update("DELETE FROM detail_pemesanan");
        jdbc.update("DELETE FROM pemesanan");
        jdbc.update("DELETE FROM kursi");
        jdbc.update("DELETE FROM tiket");
        jdbc.update("DELETE FROM konser");
        jdbc.update("DELETE FROM `user` WHERE email LIKE 'uji-lp-%'");
    }

    @Test
    void hanyaTransaksiSuksesYangDihitung() {
        pesanDanBayar(2, "SUKSES", true);      // Sukses: 2 kursi, Rp 200.000
        pesanDanBayar(1, "SUKSES", true);      // Sukses: 1 kursi, Rp 100.000
        pesanDanBayar(1, "GAGAL", true);       // Gagal
        pesanDanBayar(1, "SUKSES", false);     // signature salah -> Perlu Verifikasi
        pesanDanBayar(1, null, true);          // Pending (belum ada callback)
        buatPesananSaja(1);                    // belum mulai bayar

        assertEquals(1, laporan.jumlahTransaksi(StatusTransaksi.PERLU_VERIFIKASI));
        assertEquals(1, laporan.jumlahTransaksi(StatusTransaksi.PENDING));

        List<BarisPenjualan> hasil = laporan.penjualan(hariIni().atStartOfDay(), hariIni().plusDays(1).atStartOfDay(), null);
        assertEquals(1, hasil.size());
        BarisPenjualan b = hasil.get(0);
        assertEquals("Uji Laporan", b.namaKonser());
        assertEquals("VIP", b.kategori());
        assertEquals(2, b.jumlahPesanan());
        assertEquals(3, b.jumlahTiket());
        assertEquals(0, new BigDecimal("300000").compareTo(b.pendapatan()));
    }

    @Test
    void rentangTanggalDihormatiBatasAkhirEksklusif() {
        pesanDanBayar(1, "SUKSES", true);
        LocalDate hariIni = hariIni();
        assertTrue(laporan.penjualan(hariIni.minusDays(5).atStartOfDay(), hariIni.atStartOfDay(), null).isEmpty(),
                "sampai awal hari ini (eksklusif): pembayaran hari ini tidak ikut");
        assertTrue(laporan.penjualan(hariIni.plusDays(1).atStartOfDay(), hariIni.plusDays(9).atStartOfDay(), null).isEmpty());
        assertEquals(1, laporan.penjualan(hariIni.atStartOfDay(), hariIni.plusDays(1).atStartOfDay(), null).size());
    }

    @Test
    void tanggalDiukurDariWaktuPembayaranDiterima() {
        pesanDanBayar(1, "SUKSES", true);
        jdbc.update("UPDATE transaksi SET finalized_at = ?", Timestamp.valueOf(LocalDateTime.now().minusDays(40)));
        LocalDate hariIni = hariIni();
        assertTrue(laporan.penjualan(hariIni.atStartOfDay(), hariIni.plusDays(1).atStartOfDay(), null).isEmpty());
        assertEquals(1, laporan.penjualan(hariIni.minusDays(41).atStartOfDay(), hariIni.minusDays(39).atStartOfDay(), null).size());
    }

    @Test
    void saringanKonserHanyaMengembalikanKonserItu() {
        pesanDanBayar(2, "SUKSES", true);
        int konserLain = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (?, ?, 'Uji', 'aktif')",
                "Uji Laporan Lain", Timestamp.valueOf(LocalDateTime.now().plusDays(30)));
        int idKonserIni = jdbc.queryForObject("SELECT id_konser FROM tiket WHERE id_tiket = ?", Integer.class, idTiket);
        LocalDate h = hariIni();
        assertEquals(1, laporan.penjualan(h.atStartOfDay(), h.plusDays(1).atStartOfDay(), idKonserIni).size());
        assertTrue(laporan.penjualan(h.atStartOfDay(), h.plusDays(1).atStartOfDay(), konserLain).isEmpty());
        assertTrue(laporan.daftarKonser().stream().anyMatch(k -> k.id() == konserLain));
    }

    @Test
    void catatLaporanMenulisBarisPadaTabelLaporan() {
        laporan.catatLaporan(idPelanggan, hariIni(), hariIni().minusDays(3), hariIni(), new BigDecimal("300000"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM laporan WHERE id_user = ? AND total_penjualan = 300000",
                Integer.class, idPelanggan));
    }

    // ---------- pembantu ----------

    private LocalDate hariIni() {
        return LocalDate.now();
    }

    private int buatPesananSaja(int jumlahKursi) {
        List<Integer> kursi = new java.util.ArrayList<>();
        for (int i = 0; i < jumlahKursi; i++) {
            kursi.add(sisip("INSERT INTO kursi (id_tiket, nomor, status) VALUES (?, ?, 'Tersedia')", idTiket, "L" + (++nomor)));
        }
        return pemesananService.buatPesanan(idPelanggan, idTiket, kursi, null).idPemesanan();
    }

    /** status null = tidak ada callback. tandaSah=false mengirim signature palsu. */
    private void pesanDanBayar(int jumlahKursi, String status, boolean tandaSah) {
        int idPesanan = buatPesananSaja(jumlahKursi);
        pembayaranService.mulai(idPelanggan, idPesanan, "QRIS");
        if (status == null) return;
        String ref = jdbc.queryForObject("SELECT referensi_gateway FROM pembayaran WHERE id_pemesanan = ?", String.class, idPesanan);
        BigDecimal total = jdbc.queryForObject("SELECT total FROM pemesanan WHERE id_pemesanan = ?", BigDecimal.class, idPesanan);
        String payload = CallbackPayload.bangun(ref, status, total);
        pembayaranService.terimaCallback(payload, tandaSah ? signer.tandatangani(payload) : "0".repeat(64));
    }

    private int sisip(String sql, Object... args) {
        KeyHolder kunci = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, kunci);
        return kunci.getKey().intValue();
    }
}
