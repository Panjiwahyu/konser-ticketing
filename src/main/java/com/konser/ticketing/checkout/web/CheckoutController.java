package com.konser.ticketing.checkout.web;

import com.konser.ticketing.checkout.service.CheckoutService;
import com.konser.ticketing.checkout.service.CheckoutTidakValidException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class CheckoutController {

    private final CheckoutService service;

    public CheckoutController(CheckoutService service) {
        this.service = service;
    }

    @GetMapping("/checkout")
    public String ringkasan(@RequestParam("tiket") int idTiket,
                            @RequestParam(defaultValue = "1") int jumlah,
                            @RequestParam(required = false) String promo, Model model) {
        model.addAttribute("idTiket", idTiket);
        model.addAttribute("jumlah", jumlah);
        model.addAttribute("kodePromo", promo == null ? "" : promo);
        try {
            model.addAttribute("ringkasan", service.ringkasan(idTiket, jumlah, promo));
        } catch (CheckoutTidakValidException e) {
            model.addAttribute("galat", e.getMessage());
        }
        return "checkout/ringkasan";
    }
}
