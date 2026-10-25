package com.konser.ticketing.config;

import com.konser.ticketing.auth.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Membuat akun admin pertama dari konfigurasi (bukan dari kode). */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final AuthService auth;
    private final String nama;
    private final String email;
    private final String password;

    public AdminSeeder(AuthService auth,
                       @Value("${app.admin.nama:Admin Konser}") String nama,
                       @Value("${app.admin.email:}") String email,
                       @Value("${app.admin.password:}") String password) {
        this.auth = auth;
        this.nama = nama;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("app.admin.email/password kosong: seed admin dilewati.");
            return;
        }
        if (auth.buatAdminJikaBelumAda(nama, email, password)) {
            log.info("Akun admin dibuat: {}", email);
        }
    }
}
