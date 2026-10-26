package com.konser.ticketing.concert.web;

import com.konser.ticketing.concert.dto.KonserForm;
import com.konser.ticketing.concert.dto.TiketEditForm;
import com.konser.ticketing.concert.dto.TiketForm;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.service.KategoriDuplikatException;
import com.konser.ticketing.concert.service.KonserService;
import com.konser.ticketing.concert.service.TanggalTidakValidException;
import com.konser.ticketing.concert.service.TiketSudahDipesanException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/konser")
public class AdminKonserController {

    private final KonserService service;

    public AdminKonserController(KonserService service) {
        this.service = service;
    }

    @GetMapping
    public String daftar(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("halaman", service.daftarAdmin(page));
        return "admin/konser/list";
    }

    @GetMapping("/baru")
    public String baru(Model model) {
        model.addAttribute("form", new KonserForm());
        model.addAttribute("mode", "baru");
        return "admin/konser/form";
    }

    @PostMapping
    public String simpanBaru(@Valid @ModelAttribute("form") KonserForm form, BindingResult errors,
                             Model model, RedirectAttributes ra) {
        if (!errors.hasErrors()) {
            try {
                int id = service.buat(form);
                ra.addFlashAttribute("pesan", "Konser dibuat. Tambahkan kategori tiket di bawah.");
                return "redirect:/admin/konser/" + id + "/edit";
            } catch (TanggalTidakValidException e) {
                errors.rejectValue("tanggal", "past", e.getMessage());
            }
        }
        model.addAttribute("mode", "baru");
        return "admin/konser/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable int id, Model model) {
        isiHalamanEdit(model, id);
        return "admin/konser/form";
    }

    @PostMapping("/{id}")
    public String ubah(@PathVariable int id, @Valid @ModelAttribute("form") KonserForm form,
                       BindingResult errors, Model model, RedirectAttributes ra) {
        if (errors.hasErrors()) {
            isiHalamanEdit(model, id);
            return "admin/konser/form";
        }
        service.ubah(id, form);
        ra.addFlashAttribute("pesan", "Data konser disimpan.");
        return "redirect:/admin/konser/" + id + "/edit";
    }

    @PostMapping("/{id}/status")
    public String ubahStatus(@PathVariable int id, @RequestParam boolean aktif, RedirectAttributes ra) {
        service.ubahStatus(id, aktif ? StatusKonser.AKTIF : StatusKonser.NONAKTIF);
        ra.addFlashAttribute("pesan", aktif ? "Konser diaktifkan." : "Konser dinonaktifkan.");
        return "redirect:/admin/konser";
    }

    @PostMapping("/{id}/tiket")
    public String tambahTiket(@PathVariable int id, @Valid @ModelAttribute("tiketForm") TiketForm tiketForm,
                              BindingResult errors, Model model, RedirectAttributes ra) {
        if (!errors.hasErrors()) {
            try {
                service.tambahTiket(id, tiketForm);
                ra.addFlashAttribute("pesan", "Kategori tiket ditambahkan beserta kursinya.");
                return "redirect:/admin/konser/" + id + "/edit";
            } catch (KategoriDuplikatException e) {
                errors.rejectValue("kategori", "duplicate", e.getMessage());
            }
        }
        isiHalamanEdit(model, id);
        return "admin/konser/form";
    }

    @PostMapping("/{id}/tiket/{idTiket}")
    public String ubahTiket(@PathVariable int id, @PathVariable int idTiket,
                            @Valid @ModelAttribute TiketEditForm tiketEdit, BindingResult errors,
                            RedirectAttributes ra) {
        if (errors.hasErrors()) {
            ra.addFlashAttribute("galat", errors.getAllErrors().get(0).getDefaultMessage());
        } else {
            try {
                service.ubahTiket(id, idTiket, tiketEdit);
                ra.addFlashAttribute("pesan", "Kategori tiket diperbarui.");
            } catch (KategoriDuplikatException e) {
                ra.addFlashAttribute("galat", e.getMessage());
            }
        }
        return "redirect:/admin/konser/" + id + "/edit";
    }

    @PostMapping("/{id}/tiket/{idTiket}/hapus")
    public String hapusTiket(@PathVariable int id, @PathVariable int idTiket, RedirectAttributes ra) {
        try {
            service.hapusTiket(id, idTiket);
            ra.addFlashAttribute("pesan", "Kategori tiket dihapus.");
        } catch (TiketSudahDipesanException e) {
            ra.addFlashAttribute("galat", e.getMessage());
        }
        return "redirect:/admin/konser/" + id + "/edit";
    }

    private void isiHalamanEdit(Model model, int id) {
        model.addAttribute("detail", service.detailAdmin(id));
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", service.formKonser(id));
        }
        if (!model.containsAttribute("tiketForm")) {
            model.addAttribute("tiketForm", new TiketForm());
        }
        model.addAttribute("mode", "edit");
    }
}
