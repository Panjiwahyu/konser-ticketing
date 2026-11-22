package com.konser.ticketing.promo.web;

import com.konser.ticketing.promo.dto.PromoForm;
import com.konser.ticketing.promo.service.KodePromoDuplikatException;
import com.konser.ticketing.promo.service.PromoService;
import com.konser.ticketing.promo.service.PromoTidakValidException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/promo")
public class AdminPromoController {

    private final PromoService service;

    public AdminPromoController(PromoService service) {
        this.service = service;
    }

    @GetMapping
    public String daftar(Model model) {
        model.addAttribute("promo", service.daftar());
        return "admin/promo/list";
    }

    @GetMapping("/baru")
    public String baru(Model model) {
        model.addAttribute("form", new PromoForm());
        model.addAttribute("mode", "baru");
        return "admin/promo/form";
    }

    @PostMapping
    public String simpanBaru(@Valid @ModelAttribute("form") PromoForm form, BindingResult errors,
                             Model model, RedirectAttributes ra) {
        if (!errors.hasErrors()) {
            try {
                service.buat(form);
                ra.addFlashAttribute("pesan", "Promo dibuat.");
                return "redirect:/admin/promo";
            } catch (PromoTidakValidException e) {
                errors.rejectValue(e.getField(), "invalid", e.getMessage());
            } catch (KodePromoDuplikatException e) {
                errors.rejectValue("kode", "duplicate", e.getMessage());
            }
        }
        model.addAttribute("mode", "baru");
        return "admin/promo/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable int id, Model model) {
        model.addAttribute("form", service.form(id));
        model.addAttribute("mode", "edit");
        model.addAttribute("idPromo", id);
        return "admin/promo/form";
    }

    @PostMapping("/{id}")
    public String ubah(@PathVariable int id, @Valid @ModelAttribute("form") PromoForm form,
                       BindingResult errors, Model model, RedirectAttributes ra) {
        if (!errors.hasErrors()) {
            try {
                service.ubah(id, form);
                ra.addFlashAttribute("pesan", "Promo disimpan.");
                return "redirect:/admin/promo";
            } catch (PromoTidakValidException e) {
                errors.rejectValue(e.getField(), "invalid", e.getMessage());
            } catch (KodePromoDuplikatException e) {
                errors.rejectValue("kode", "duplicate", e.getMessage());
            }
        }
        model.addAttribute("mode", "edit");
        model.addAttribute("idPromo", id);
        return "admin/promo/form";
    }
}
