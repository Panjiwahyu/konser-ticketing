package com.konser.ticketing.laporan.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.laporan.service.LaporanService;
import com.konser.ticketing.laporan.service.LaporanService.Periode;
import com.konser.ticketing.laporan.service.PeriodeTidakValidException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;

/** Laporan penjualan. /admin/** sudah dibatasi untuk ROLE_ADMIN di SecurityConfig. */
@Controller
public class LaporanController {

    private final LaporanService service;

    public LaporanController(LaporanService service) {
        this.service = service;
    }

    @GetMapping("/admin/laporan")
    public String laporan(@AuthenticationPrincipal AppUserDetails admin,
                          @RequestParam(required = false) String mulai,
                          @RequestParam(required = false) String akhir,
                          @RequestParam(required = false) Integer konser, Model model) {
        model.addAttribute("daftarKonser", service.daftarKonser());
        model.addAttribute("konser", konser);
        try {
            Periode p = service.periode(mulai, akhir);
            model.addAttribute("mulai", p.mulai().toString());
            model.addAttribute("akhir", p.akhir().toString());
            model.addAttribute("laporan", service.buatLaporan(admin.getId(), p, konser));
        } catch (PeriodeTidakValidException e) {
            model.addAttribute("galat", e.getMessage());
            model.addAttribute("mulai", mulai == null ? "" : mulai);
            model.addAttribute("akhir", akhir == null ? "" : akhir);
        }
        return "admin/laporan/index";
    }

    @GetMapping("/admin/laporan.csv")
    public ResponseEntity<byte[]> csv(@RequestParam(required = false) String mulai,
                                      @RequestParam(required = false) String akhir,
                                      @RequestParam(required = false) Integer konser) {
        Periode p;
        try {
            p = service.periode(mulai, akhir);
        } catch (PeriodeTidakValidException e) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_PLAIN)
                    .body(e.getMessage().getBytes(StandardCharsets.UTF_8));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(service.namaFileCsv(p)).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .body(service.csv(p, konser));
    }
}
