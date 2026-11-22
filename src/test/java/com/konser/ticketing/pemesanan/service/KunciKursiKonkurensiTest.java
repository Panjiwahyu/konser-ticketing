package com.konser.ticketing.pemesanan.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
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
 * Test konkurensi pada MySQL/MariaDB sungguhan (kunci baris InnoDB tidak bisa ditiru H2).
 *
 * Syarat: database kosong "ticketing_konser_test" sudah dibuat (lihat application-test.properties).
 * Test menolak berjalan bila database aktif namanya tidak berakhiran "_test", karena test ini
 * menghapus isi tabel.
 */
@SpringBootTest
@ActiveProfiles({"local", "test"})
class KunciKursiKonkurensiTest {

    private static final int PUTARAN = 15;

    @Autowired PemesananService service;
    @Autowired JdbcTemplate jdbc;

    int idKonser;
    int idTiket;
    final List<Integer> pengguna = new ArrayList<>();

    @BeforeEach
    void siapkan() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(db != null && db.endsWith("_test"),
                "Test ini hanya boleh berjalan di database berakhiran _test, tetapi aktif: " + db);

        jdbc.update("DELETE FROM detail_pemesanan");
        jdbc.update("DELETE FROM pemesanan");
        jdbc.update("DELETE FROM kursi");
        jdbc.update("DELETE FROM tiket");
        jdbc.update("DELETE FROM konser");
        jdbc.update("DELETE FROM promo");
        jdbc.update("DELETE FROM `user` WHERE email LIKE 'uji-%'");

        idKonser = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (?, ?, 'Uji', 'aktif')",
                "Uji Konkurensi", Timestamp.valueOf(LocalDateTime.now().plusDays(30)));
        idTiket = sisip("INSERT INTO tiket (id_konser, kategori, harga, kuota) VALUES (?, 'VIP', 100000.00, 500)", idKonser);
        pengguna.clear();
        for (int i = 0; i < 8; i++) {
            pengguna.add(sisip("INSERT INTO `user` (nama, email, password, role) VALUES (?, ?, 'x', 'pelanggan')",
                    "Penguji " + i, "uji-" + i + "@test.id"));
        }
    }

    @Test
    void delapanPemesanRebutSatuKursiTepatSatuBerhasil() throws Exception {
        for (int putaran = 0; putaran < PUTARAN; putaran++) {
            int kursi = buatKursi("A" + putaran);
            List<Callable<Object>> tugas = new ArrayList<>();
            for (int u : pengguna) {
                tugas.add(() -> service.buatPesanan(u, idTiket, List.of(kursi), null));
            }
            List<Object> hasil = serempak(tugas);

            long berhasil = hasil.stream().filter(h -> !(h instanceof Throwable)).count();
            assertEquals(1, berhasil, "putaran " + putaran + ": " + hasil);
            hasil.stream().filter(h -> h instanceof Throwable)
                    .forEach(h -> assertTrue(h instanceof KursiTidakTersediaException, "galat tak terduga: " + h));
            assertEquals(1, hitung("SELECT COUNT(*) FROM detail_pemesanan WHERE id_kursi = ?", kursi));
            assertEquals("Pending", jdbc.queryForObject("SELECT status FROM kursi WHERE id_kursi = ?", String.class, kursi));
        }
    }

    @Test
    void urutanKursiBerlawananTidakDeadlockDanTepatSatuBerhasil() throws Exception {
        for (int putaran = 0; putaran < PUTARAN; putaran++) {
            int k1 = buatKursi("B" + putaran + "a");
            int k2 = buatKursi("B" + putaran + "b");
            List<Callable<Object>> tugas = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                int u = pengguna.get(i);
                List<Integer> minta = (i % 2 == 0) ? List.of(k1, k2) : List.of(k2, k1); // sengaja terbalik
                tugas.add(() -> service.buatPesanan(u, idTiket, minta, null));
            }
            List<Object> hasil = serempak(tugas);

            assertEquals(1, hasil.stream().filter(h -> !(h instanceof Throwable)).count(), "putaran " + putaran + ": " + hasil);
            hasil.stream().filter(h -> h instanceof Throwable)
                    .forEach(h -> assertTrue(h instanceof KursiTidakTersediaException, "galat tak terduga: " + h));
            assertEquals(2, hitung("SELECT COUNT(*) FROM detail_pemesanan WHERE id_kursi IN (?, ?)", k1, k2));
        }
    }

    @Test
    void kuotaPromoTerakhirHanyaDiperolehSatuPemesan() throws Exception {
        sisip("INSERT INTO promo (kode, tipe_diskon, nilai_diskon, berlaku_mulai, berlaku_sampai, kuota) VALUES ('UJI1', 'nominal', 10000, ?, ?, 1)",
                java.sql.Date.valueOf(LocalDate.now().minusDays(1)), java.sql.Date.valueOf(LocalDate.now().plusDays(30)));
        List<Callable<Object>> tugas = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int u = pengguna.get(i);
            int kursi = buatKursi("C" + i);
            tugas.add(() -> service.buatPesanan(u, idTiket, List.of(kursi), "UJI1"));
        }
        List<Object> hasil = serempak(tugas);

        assertTrue(hasil.stream().noneMatch(h -> h instanceof Throwable), "semua pesanan harus berhasil: " + hasil);
        assertEquals(1, hitung("SELECT COUNT(*) FROM pemesanan WHERE id_promo IS NOT NULL"));
        assertEquals(0, hitung("SELECT kuota FROM promo WHERE kode = 'UJI1'"));
    }

    @Test
    void pembatalanMelepasKursiDanMengembalikanKuota() {
        sisip("INSERT INTO promo (kode, tipe_diskon, nilai_diskon, berlaku_mulai, berlaku_sampai, kuota) VALUES ('UJI2', 'persen', 10, ?, ?, 1)",
                java.sql.Date.valueOf(LocalDate.now().minusDays(1)), java.sql.Date.valueOf(LocalDate.now().plusDays(30)));
        int kursi = buatKursi("D1");
        int idPesanan = service.buatPesanan(pengguna.get(0), idTiket, List.of(kursi), "UJI2").idPemesanan();
        assertEquals(0, hitung("SELECT kuota FROM promo WHERE kode = 'UJI2'"));

        assertTrue(service.batalkan(pengguna.get(0), idPesanan));
        assertFalse(service.batalkan(pengguna.get(0), idPesanan));
        assertEquals("Tersedia", jdbc.queryForObject("SELECT status FROM kursi WHERE id_kursi = ?", String.class, kursi));
        assertEquals("Dibatalkan", jdbc.queryForObject("SELECT status_pesanan FROM pemesanan WHERE id_pemesanan = ?", String.class, idPesanan));
        assertEquals(1, hitung("SELECT kuota FROM promo WHERE kode = 'UJI2'"));
    }

    @Test
    void pesananKedaluwarsaDilepasOlehScheduler() {
        int kursi = buatKursi("E1");
        int idPesanan = service.buatPesanan(pengguna.get(0), idTiket, List.of(kursi), null).idPemesanan();
        assertEquals(0, service.lepasKedaluwarsa());                       // belum lewat batas

        jdbc.update("UPDATE kursi SET locked_until = ? WHERE id_kursi = ?",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), kursi); // mensimulasikan 10 menit berlalu
        assertEquals(1, service.lepasKedaluwarsa());
        assertEquals("Tersedia", jdbc.queryForObject("SELECT status FROM kursi WHERE id_kursi = ?", String.class, kursi));
        assertEquals("Dibatalkan", jdbc.queryForObject("SELECT status_pesanan FROM pemesanan WHERE id_pemesanan = ?", String.class, idPesanan));
        assertDoesNotThrow(() -> service.buatPesanan(pengguna.get(1), idTiket, List.of(kursi), null));
    }

    // ---------- pembantu ----------

    private int buatKursi(String nomor) {
        return sisip("INSERT INTO kursi (id_tiket, nomor, status) VALUES (?, ?, 'Tersedia')", idTiket, nomor);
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

    /** Menjalankan semua tugas pada saat yang hampir sama. Hasil: nilai kembalian atau Throwable-nya. */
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
