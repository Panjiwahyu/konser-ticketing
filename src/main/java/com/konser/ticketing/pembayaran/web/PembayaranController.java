package com.konser.ticketing.pembayaran.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.pembayaran.service.PembayaranService;
import com.konser.ticketing.pembayaran.service.PembayaranTidakValidException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PembayaranController {

    private final PembayaranService service;

    public PembayaranController(PembayaranService service) {
        this.service = service;
    }

    @PostMapping("/pesanan/{id}/bayar")
    public String bayar(@AuthenticationPrincipal AppUserDetails user, @PathVariable int id,
                        @RequestParam(required = false) String metode, RedirectAttributes ra) {
        try {
            service.mulai(user.getId(), id, metode);
            ra.addFlashAttribute("pesan", "Instruksi pembayaran dibuat. Selesaikan pembayaran sebelum batas waktu.");
        } catch (PembayaranTidakValidException e) {
            ra.addFlashAttribute("galat", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            ra.addFlashAttribute("galat", "Sistem sedang sibuk. Silakan coba lagi.");
        }
        return "redirect:/pesanan/" + id;
    }
}
