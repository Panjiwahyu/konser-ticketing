package com.konser.ticketing.auth.service;

import com.konser.ticketing.auth.dto.RegisterForm;
import com.konser.ticketing.auth.model.Role;
import com.konser.ticketing.auth.model.User;
import com.konser.ticketing.auth.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public AuthService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    /** prosedurRegistrasi (DPPL 3.5): cek email, hash BCrypt, simpan sebagai pelanggan. */
    @Transactional
    public int registrasi(RegisterForm form) {
        String email = normalisasi(form.getEmail());
        if (users.existsByEmail(email)) {
            throw new EmailSudahTerdaftarException(email);
        }
        User baru = new User(null, form.getNama().trim(), email,
                encoder.encode(form.getPassword()), Role.PELANGGAN, null);
        try {
            return users.insert(baru);
        } catch (DuplicateKeyException e) {
            // dua pendaftaran bersamaan dengan email sama: UNIQUE di database yang menang
            throw new EmailSudahTerdaftarException(email);
        }
    }

    /** Membuat admin bila belum ada (dipakai AdminSeeder). */
    @Transactional
    public boolean buatAdminJikaBelumAda(String nama, String email, String passwordMentah) {
        String e = normalisasi(email);
        if (users.existsByEmail(e)) {
            return false;
        }
        users.insert(new User(null, nama, e, encoder.encode(passwordMentah), Role.ADMIN, null));
        return true;
    }

    public static String normalisasi(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
