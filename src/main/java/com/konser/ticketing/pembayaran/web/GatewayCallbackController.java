package com.konser.ticketing.pembayaran.web;

import com.konser.ticketing.pembayaran.service.HasilCallback;
import com.konser.ticketing.pembayaran.service.PayloadTidakValidException;
import com.konser.ticketing.pembayaran.service.PembayaranService;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Endpoint callback gateway. Tanpa login dan tanpa CSRF (dipanggil server gateway); keamanannya
 * ada pada tanda tangan HMAC. Isi dibaca mentah agar tanda tangan dihitung atas byte yang sama.
 */
@Controller
public class GatewayCallbackController {

    private final PembayaranService service;

    public GatewayCallbackController(PembayaranService service) {
        this.service = service;
    }

    @PostMapping("/api/gateway/callback")
    @ResponseBody
    public ResponseEntity<String> terima(@RequestBody String payload,
                                         @RequestHeader(name = "X-Signature", required = false) String signature) {
        try {
            HasilCallback hasil = service.terimaCallback(payload, signature);
            return ResponseEntity.ok(hasil.name());                  // duplikat dan referensi asing tetap 200
        } catch (PayloadTidakValidException e) {
            return ResponseEntity.badRequest().body("PAYLOAD_TIDAK_VALID");
        } catch (PessimisticLockingFailureException e) {
            return ResponseEntity.status(503).body("COBA_LAGI");     // gateway akan mengirim ulang
        }
    }
}
