package com.konser.ticketing.pemesanan.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.pemesanan.service.RiwayatService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class RiwayatController {

    private final RiwayatService service;

    public RiwayatController(RiwayatService service) {
        this.service = service;
    }

    @GetMapping("/pesanan")
    public String riwayat(@AuthenticationPrincipal AppUserDetails user, Model model) {
        model.addAttribute("daftar", service.riwayat(user.getId()));
        return "pesanan/riwayat";
    }
}
