package com.konser.ticketing.tiket.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.tiket.service.ETiketService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Unduh e-ticket. Semua rute memeriksa kepemilikan di service. */
@Controller
public class ETiketController {

    private final ETiketService service;

    public ETiketController(ETiketService service) {
        this.service = service;
    }

    @GetMapping("/tiket/{kode}/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal AppUserDetails user, @PathVariable String kode) {
        byte[] isi = service.pdf(user.getId(), kode);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("e-ticket-" + kode + ".pdf").build().toString())
                .cacheControl(CacheControl.noStore())
                .body(isi);
    }

    @GetMapping("/tiket/{kode}/qr.svg")
    public ResponseEntity<String> qr(@AuthenticationPrincipal AppUserDetails user, @PathVariable String kode) {
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .cacheControl(CacheControl.noStore())
                .body(service.qrSvg(user.getId(), kode));
    }
}
