package com.konser.ticketing.verifikasi.service;

import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.service.HasilCallback;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dua (atau lebih) admin memutuskan transaksi yang sama pada saat yang bersamaan, pada MySQL/MariaDB sungguhan.
 * Syarat: database "ticketing_konser_test" (lihat application-test.properties). Menolak berjalan bila nama database
 * aktif tidak berakhiran "_test". Test membersihkan data buatannya sendiri setelah selesai.
 */
@SpringBootTest
@ActiveProfiles({"local", "test"})
class VerifikasiKonkurensiTest {

    private static final int PUTARAN = 10;

    @Autowired PemesananService pemesananService;
    @Autowired PembayaranService pembayaranService;
    @Autowired VerifikasiService verifikasi;
    @Autowired JdbcTemplate jdbc;

    int idTiket;
    int idPelanggan;
    final List<Integer> admin = new ArrayList<>();

    @BeforeEach
    void siapkan() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(db != null && db.endsWith("_test"),
                "Test ini hanya boleh berjalan di database berakhiran _test, tetapi aktif: " + db);
        bersihkan();
        int idKonser = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (?, ?, 'Uji', 'aktif')",
                "Uji Verifikasi", Timestamp.valueOf(LocalDateTime.now().plusDays(30)));
        idTiket = sisip("INSERT INTO tiket (id_konser, kategori, harga, kuota) VALUES (?, 'VIP', 100000.00, 500)", idKonser);
        idPelanggan = sisip("INSERT INTO `user` (nama, email, password, role) VALUES ('Pembeli Uji', 'uji-vf-pembeli@test.id', 'x', 'pelanggan')");
        admin.clear();
        for (int i = 0; i < 4; i++) {
            admin.add(sisip("INSERT INTO `user` (nama, email, password, role) VALUES (?, ?, 'x', 'admin')",
                    "Admin Uji " + i, "uji-vf-admin" + i + "@test.id"));
        }
    }

    @AfterEach
    void bersihkan() {
        jdbc.update("DELETE FROM log_verifikasi");
        jdbc.update("DELETE FROM e_ticket");
        jdbc.update("DELETE FROM transaksi");
        jdbc.update("DELETE FROM pembayaran");
        jdbc.update("DELETE FROM detail_pemesanan");
        jdbc.update("DELETE FROM pemesanan");
        jdbc.update("DELETE FROM kursi");
        jdbc.update("DELETE FROM tiket");
        jdbc.update("DELETE FROM konser");
        jdbc.update("DELETE FROM `user` WHERE email LIKE 'uji-vf-%'");
    }

    @Test
    void empatAdminMemutuskanSerempakTepatSatuYangBerhasil() throws Exception {
        for (int putaran = 0; putaran < PUTARAN; putaran++) {
            int idTransaksi = buatTransaksiPerluVerifikasi("P" + putaran);

            List<Callable<Object>> tugas = new ArrayList<>();
            for (int i = 0; i < admin.size(); i++) {
                int a = admin.get(i);
                if (i % 2 == 0) {
                    tugas.add(() -> { verifikasi.setujui(idTransaksi, a, "ok"); return "setuju"; });
                } else {
                    tugas.add(() -> { verifikasi.tolak(idTransaksi, a, "palsu"); return "tolak"; });
                }
            }
            List<Object> hasil = serempak(tugas);

            assertEquals(1, hasil.stream().filter(h -> !(h instanceof Throwable)).count(), "putaran " + putaran + ": " + hasil);
            hasil.stream().filter(h -> h instanceof Throwable)
                    .forEach(h -> assertTrue(h instanceof KeputusanSudahDiambilException, "galat tak terduga: " + h));

            assertEquals(1, hitung("SELECT COUNT(*) FROM log_verifikasi WHERE id_transaksi = ?", idTransaksi));
            String status = jdbc.queryForObject("SELECT status_transaksi FROM transaksi WHERE id_transaksi = ?", String.class, idTransaksi);
            String keputusan = jdbc.queryForObject("SELECT keputusan FROM log_verifikasi WHERE id_transaksi = ?", String.class, idTransaksi);
            int tiket = hitung("SELECT COUNT(*) FROM e_ticket WHERE id_transaksi = ?", idTransaksi);
            if ("Setuju".equals(keputusan)) {
                assertEquals("Sukses", status);
                assertEquals(2, tiket, "dua kursi = dua e-ticket, tanpa duplikat");
                assertEquals(2, hitung("SELECT COUNT(*) FROM kursi WHERE status = 'Terjual' AND nomor LIKE ?", "P" + putaran + "%"));
            } else {
                assertEquals("Tolak", keputusan);
                assertEquals("Gagal", status);
                assertEquals(0, tiket);
                assertEquals(2, hitung("SELECT COUNT(*) FROM kursi WHERE status = 'Tersedia' AND nomor LIKE ?", "P" + putaran + "%"));
            }
        }
    }

    // ---------- pembantu ----------

    /** Pesanan dua kursi, dibayar, lalu callback dengan signature salah sehingga transaksi menjadi Perlu Verifikasi. */
    private int buatTransaksiPerluVerifikasi(String awalan) {
        int k1 = sisip("INSERT INTO kursi (id_tiket, nomor, status) VALUES (?, ?, 'Tersedia')", idTiket, awalan + "a");
        int k2 = sisip("INSERT INTO kursi (id_tiket, nomor, status) VALUES (?, ?, 'Tersedia')", idTiket, awalan + "b");
        int idPesanan = pemesananService.buatPesanan(idPelanggan, idTiket, List.of(k1, k2), null).idPemesanan();
        pembayaranService.mulai(idPelanggan, idPesanan, "QRIS");
        String ref = jdbc.queryForObject("SELECT referensi_gateway FROM pembayaran WHERE id_pemesanan = ?", String.class, idPesanan);
        BigDecimal total = jdbc.queryForObject("SELECT total FROM pemesanan WHERE id_pemesanan = ?", BigDecimal.class, idPesanan);
        String payload = CallbackPayload.bangun(ref, "SUKSES", total);
        assertEquals(HasilCallback.PERLU_VERIFIKASI, pembayaranService.terimaCallback(payload, "0".repeat(64)));
        return jdbc.queryForObject("SELECT id_transaksi FROM transaksi WHERE id_pemesanan = ?", Integer.class, idPesanan);
    }

    private int hitung(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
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

    private List<Object> serempak(List<Callable<Object>> tugas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tugas.size());
        try {
            CountDownLatch siap = new CountDownLatch(tugas.size());
            CountDownLatch mulai = new CountDownLatch(1);
            List<Future<Object>> masa = new ArrayList<>();
            for (Callable<Object> t : tugas) {
                masa.add(pool.submit(() -> {
                    siap.countDown();
                    mulai.await();
                    return t.call();
                }));
            }
            siap.await();
            mulai.countDown();
            List<Object> hasil = new ArrayList<>();
            for (Future<Object> f : masa) {
                try {
                    hasil.add(f.get(60, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    hasil.add(e.getCause());
                }
            }
            return hasil;
        } finally {
            pool.shutdownNow();
        }
    }
}
