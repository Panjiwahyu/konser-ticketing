package com.konser.ticketing.concert.web;

import com.konser.ticketing.concert.service.KonserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class KonserPublikController {

    private final KonserService service;

    public KonserPublikController(KonserService service) {
        this.service = service;
    }

    @GetMapping("/konser")
    public String daftar(@RequestParam(required = false) String q,
                         @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("halaman", service.daftarPublik(q, page));
        model.addAttribute("q", q == null ? "" : q);
        return "konser/list";
    }

    @GetMapping("/konser/{id}")
    public String detail(@PathVariable int id, Model model) {
        model.addAttribute("konser", service.detailPublik(id));
        return "konser/detail";
    }
}
