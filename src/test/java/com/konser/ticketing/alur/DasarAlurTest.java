package com.konser.ticketing.alur;

import com.konser.ticketing.auth.dto.RegisterForm;
import com.konser.ticketing.auth.model.User;
import com.konser.ticketing.auth.repository.UserRepository;
import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.auth.service.AuthService;
import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pembayaran.service.HasilCallback;
import com.konser.ticketing.pembayaran.service.PembayaranService;
import com.konser.ticketing.pemesanan.service.PemesananService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dasar tes lintas alur: aplikasi utuh (Spring + MySQL/MariaDB sungguhan) dengan satu konser, satu kategori
 * tiket (Rp 100.000), sepuluh kursi, dua pelanggan, dan satu admin. Syarat: database "ticketing_konser_test"
 * (lihat application-test.properties). Test menolak berjalan bila nama database aktif tidak berakhiran "_test".
 * Seluruh data buatan test dihapus setelah tiap test.
 */
@SpringBootTest
@ActiveProfiles({"local", "test"})
abstract class DasarAlurTest {

    static final String SANDI = "rahasia123";
    static final String AWALAN_EMAIL = "uji-alur-";
    static final String EMAIL_A = AWALAN_EMAIL + "a@test.id";
    static final String EMAIL_B = AWALAN_EMAIL + "b@test.id";
    static final String EMAIL_ADMIN = AWALAN_EMAIL + "admin@test.id";

    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected AuthService auth;
    @Autowired protected UserRepository users;
    @Autowired protected PemesananService pemesanan;
    @Autowired protected PembayaranService pembayaran;
    @Autowired protected GatewaySigner signer;
    @Autowired private WebApplicationContext konteksWeb;
    @Autowired private FilterChainProxy filterKeamanan;
    protected MockMvc mvc;

    protected int idKonser;
    protected int idTiket;
    protected int pelangganA;
    protected int pelangganB;
    protected int admin;
    private final Deque<Integer> kursiBebas = new ArrayDeque<>();

    @BeforeEach
    void siapkanDasar() {
        String db = jdbc.queryForObject("SELECT DATABASE()", String.class);
        assertTrue(db != null && db.endsWith("_test"),
                "Test ini hanya boleh berjalan di database berakhiran _test, tetapi aktif: " + db);
        // MockMvc dirakit manual (dengan filter Spring Security) agar tidak butuh modul test tambahan
        mvc = MockMvcBuilders.webAppContextSetup(konteksWeb).addFilters(filterKeamanan).build();
        bersihkanDasar();
        idKonser = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES (?, ?, 'Uji', 'aktif')",
                "Uji Alur", Timestamp.valueOf(LocalDateTime.now().plusDays(30)));
        idTiket = sisip("INSERT INTO tiket (id_konser, kategori, harga, kuota) VALUES (?, 'VIP', 100000.00, 500)", idKonser);
        kursiBebas.clear();
        for (int i = 1; i <= 10; i++) {
            kursiBebas.add(sisip("INSERT INTO kursi (id_tiket, nomor, status) VALUES (?, ?, 'Tersedia')",
                    idTiket, String.format("A%02d", i)));
        }
        pelangganA = daftar("Pembeli A", EMAIL_A);
        pelangganB = daftar("Pembeli B", EMAIL_B);
        auth.buatAdminJikaBelumAda("Admin Uji", EMAIL_ADMIN, SANDI);
        admin = users.findByEmail(EMAIL_ADMIN).orElseThrow().idUser();
    }

    @AfterEach
    void bersihkanDasar() {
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
        jdbc.update("DELETE FROM `user` WHERE email LIKE '" + AWALAN_EMAIL + "%'");
    }

    // ---------- pembantu ----------

    protected int daftar(String nama, String email) {
        RegisterForm f = new RegisterForm();
        f.setNama(nama);
        f.setEmail(email);
        f.setPassword(SANDI);
        f.setKonfirmasi(SANDI);
        return auth.registrasi(f);
    }

    /** Memesan sejumlah kursi (VIP, tanpa promo) dan mengembalikan id pemesanan. */
    protected int pesan(int idUser, int jumlah) {
        List<Integer> kursi = new ArrayList<>();
        for (int i = 0; i < jumlah; i++) {
            kursi.add(kursiBebas.poll());
        }
        return pemesanan.buatPesanan(idUser, idTiket, kursi, null).idPemesanan();
    }

    /** Memulai pembayaran QRIS lalu mengirim callback. status null = tanpa callback. */
    protected HasilCallback bayar(int idUser, int idPesanan, String status, boolean tandaSah) {
        pembayaran.mulai(idUser, idPesanan, "QRIS");
        if (status == null) {
            return null;
        }
        String payload = CallbackPayload.bangun(referensi(idPesanan), status, total(idPesanan));
        return pembayaran.terimaCallback(payload, tandaSah ? signer.tandatangani(payload) : "0".repeat(64));
    }

    /** Callback tambahan untuk pesanan yang sudah dibayar (mis. duplikat). */
    protected HasilCallback kirimCallback(int idPesanan, String status) {
        String payload = CallbackPayload.bangun(referensi(idPesanan), status, total(idPesanan));
        return pembayaran.terimaCallback(payload, signer.tandatangani(payload));
    }

    protected String referensi(int idPesanan) {
        return jdbc.queryForObject("SELECT referensi_gateway FROM pembayaran WHERE id_pemesanan = ?", String.class, idPesanan);
    }

    protected BigDecimal total(int idPesanan) {
        return jdbc.queryForObject("SELECT total FROM pemesanan WHERE id_pemesanan = ?", BigDecimal.class, idPesanan);
    }

    protected int idTransaksi(int idPesanan) {
        return jdbc.queryForObject("SELECT id_transaksi FROM transaksi WHERE id_pemesanan = ?", Integer.class, idPesanan);
    }

    protected String statusTransaksi(int idPesanan) {
        return jdbc.queryForObject("SELECT status_transaksi FROM transaksi WHERE id_pemesanan = ?", String.class, idPesanan);
    }

    protected String statusPesanan(int idPesanan) {
        return jdbc.queryForObject("SELECT status_pesanan FROM pemesanan WHERE id_pemesanan = ?", String.class, idPesanan);
    }

    protected List<String> kodeTiket(int idPesanan) {
        return jdbc.queryForList("SELECT e.kode_tiket FROM e_ticket e JOIN transaksi t ON t.id_transaksi = e.id_transaksi "
                + "WHERE t.id_pemesanan = ? ORDER BY e.id_eticket", String.class, idPesanan);
    }

    protected int hitungKursi(String status) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM kursi WHERE id_tiket = ? AND status = ?", Integer.class, idTiket, status);
    }

    /** Sesi yang sudah login sebagai pengguna dengan email tersebut (tanpa melewati halaman login). */
    protected MockHttpSession sesi(String email) {
        User u = users.findByEmail(email).orElseThrow();
        AppUserDetails detail = new AppUserDetails(u);
        SecurityContext konteks = SecurityContextHolder.createEmptyContext();
        konteks.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(detail, null, detail.getAuthorities()));
        MockHttpSession sesi = new MockHttpSession();
        sesi.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, konteks);
        return sesi;
    }

    protected int sisip(String sql, Object... args) {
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
