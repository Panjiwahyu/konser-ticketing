package com.konser.ticketing.pembayaran.gateway;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Format isi callback: referensi=...&status=SUKSES|GAGAL&nominal=900000.00 (bentuk form, tanpa JSON). */
public final class CallbackPayload {

    private CallbackPayload() {
    }

    public static String bangun(String referensi, String status, BigDecimal nominal) {
        return "referensi=" + URLEncoder.encode(referensi, StandardCharsets.UTF_8)
                + "&status=" + URLEncoder.encode(status, StandardCharsets.UTF_8)
                + "&nominal=" + nominal.toPlainString();
    }

    /** Menguraikan pasangan kunci=nilai. Tidak melempar galat; bagian yang rusak dilewati. */
    public static Map<String, String> urai(String payload) {
        Map<String, String> hasil = new HashMap<>();
        if (payload == null) {
            return hasil;
        }
        for (String bagian : payload.split("&")) {
            int sama = bagian.indexOf('=');
            if (sama <= 0) {
                continue;
            }
            try {
                hasil.put(URLDecoder.decode(bagian.substring(0, sama), StandardCharsets.UTF_8),
                        URLDecoder.decode(bagian.substring(sama + 1), StandardCharsets.UTF_8));
            } catch (IllegalArgumentException e) {
                // pasangan rusak dilewati
            }
        }
        return hasil;
    }
}
