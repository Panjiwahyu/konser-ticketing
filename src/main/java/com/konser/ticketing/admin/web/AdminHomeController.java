package com.konser.ticketing.admin.web;

import com.konser.ticketing.laporan.service.LaporanService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminHomeController {

    private final LaporanService laporan;

    public AdminHomeController(LaporanService laporan) {
        this.laporan = laporan;
    }

    @GetMapping("/admin")
    public String index(Model model) {
        model.addAttribute("d", laporan.dasbor());
        return "admin/index";
    }
}
