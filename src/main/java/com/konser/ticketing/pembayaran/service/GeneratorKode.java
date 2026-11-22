package com.konser.ticketing.pembayaran.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Pembangkit kode acak. Dipisah agar test bisa menggantinya dengan kode yang pasti. */
@Component
public class GeneratorKode {

    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("yyyyMMdd");
    private final SecureRandom acak = new SecureRandom();

    /** Referensi pembayaran: sulit ditebak karena callback mencari transaksi berdasarkan nilai ini. */
    public String referensi(int idPemesanan, LocalDate hari) {
        return "ORD-" + hari.format(TANGGAL) + "-" + String.format("%06d", idPemesanan) + "-"
                + String.format("%08X", acak.nextInt());
    }

    public String kodeTiket() {
        return "TKT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
