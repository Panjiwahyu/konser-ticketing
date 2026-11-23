package com.konser.ticketing.common.web;

import com.konser.ticketing.concert.dto.KonserItem;
import com.konser.ticketing.concert.service.KonserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class HomeController {

    private final KonserService konserService;

    public HomeController(KonserService konserService) {
        this.konserService = konserService;
    }

    @GetMapping("/")
    public String home(Model model) {
        List<KonserItem> daftar = konserService.daftarPublik(null, 1).item();
        model.addAttribute("unggulan", daftar.isEmpty() ? null : daftar.get(0));
        model.addAttribute("mendatang", daftar.stream().limit(4).toList());
        return "home";
    }
}
