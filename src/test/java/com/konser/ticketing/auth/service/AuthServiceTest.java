package com.konser.ticketing.auth.service;

import com.konser.ticketing.auth.dto.RegisterForm;
import com.konser.ticketing.auth.model.Role;
import com.konser.ticketing.auth.model.User;
import com.konser.ticketing.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    /** Repository palsu di memori, tanpa database. */
    static class FakeUserRepository implements UserRepository {
        final List<User> data = new ArrayList<>();

        @Override
        public Optional<User> findByEmail(String email) {
            return data.stream().filter(u -> u.email().equals(email)).findFirst();
        }

        @Override
        public boolean existsByEmail(String email) {
            return findByEmail(email).isPresent();
        }

        @Override
        public int insert(User user) {
            int id = data.size() + 1;
            data.add(new User(id, user.nama(), user.email(), user.password(), user.role(), null));
            return id;
        }
    }

    private FakeUserRepository repo;
    private PasswordEncoder encoder;
    private AuthService service;

    @BeforeEach
    void setUp() {
        repo = new FakeUserRepository();
        encoder = new BCryptPasswordEncoder();
        service = new AuthService(repo, encoder);
    }

    private RegisterForm form(String nama, String email, String password) {
        RegisterForm f = new RegisterForm();
        f.setNama(nama);
        f.setEmail(email);
        f.setPassword(password);
        f.setKonfirmasi(password);
        return f;
    }

    @Test
    void registrasiMenyimpanHashDanRolePelanggan() {
        service.registrasi(form("Dina", "dina@mail.id", "rahasia123"));

        User u = repo.findByEmail("dina@mail.id").orElseThrow();
        assertEquals(Role.PELANGGAN, u.role());
        assertNotEquals("rahasia123", u.password());
        assertTrue(encoder.matches("rahasia123", u.password()));
    }

    @Test
    void emailDinormalisasiKeHurufKecil() {
        service.registrasi(form("Dina", "  Dina@Mail.ID ", "rahasia123"));
        assertTrue(repo.existsByEmail("dina@mail.id"));
    }

    @Test
    void emailDuplikatDitolak() {
        service.registrasi(form("Dina", "dina@mail.id", "rahasia123"));
        assertThrows(EmailSudahTerdaftarException.class,
                () -> service.registrasi(form("Dina Lain", "DINA@mail.id", "passwordlain1")));
        assertEquals(1, repo.data.size());
    }

    @Test
    void adminSeedHanyaDibuatSekali() {
        assertTrue(service.buatAdminJikaBelumAda("Admin", "admin@konser.id", "admin12345"));
        assertFalse(service.buatAdminJikaBelumAda("Admin", "admin@konser.id", "admin12345"));
        assertEquals(Role.ADMIN, repo.findByEmail("admin@konser.id").orElseThrow().role());
    }
}
