package com.konser.ticketing.pembayaran.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Tanda tangan HMAC-SHA256 (heksadesimal huruf kecil) atas isi callback. Secret jangan di-commit. */
@Component
public class GatewaySigner {

    private final byte[] secret;

    public GatewaySigner(@Value("${ticketing.gateway.secret:dev-secret-simulasi-ganti-di-local}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String tandatangani(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] hasil = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hasil.length * 2);
            for (byte b : hasil) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("HMAC tidak tersedia", e);
        }
    }

    /** Perbandingan waktu-konstan agar tanda tangan tidak bisa ditebak dari lamanya pemeriksaan. */
    public boolean valid(String payload, String signature) {
        if (payload == null || signature == null || signature.isBlank()) {
            return false;
        }
        byte[] harapan = tandatangani(payload).getBytes(StandardCharsets.UTF_8);
        byte[] diterima = signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(harapan, diterima);
    }
}
