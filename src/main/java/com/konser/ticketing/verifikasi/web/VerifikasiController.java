package com.konser.ticketing.verifikasi.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.pembayaran.service.FinalisasiTidakDapatDilakukanException;
import com.konser.ticketing.verifikasi.service.KeputusanSudahDiambilException;
import com.konser.ticketing.verifikasi.service.KeputusanTidakValidException;
import com.konser.ticketing.verifikasi.service.VerifikasiService;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Validasi pembayaran oleh admin. Seluruh /admin/** sudah dibatasi untuk ROLE_ADMIN di SecurityConfig. */
@Controller
public class VerifikasiController {

    private final VerifikasiService service;

    public VerifikasiController(VerifikasiService service) {
        this.service = service;
    }

    @GetMapping("/admin/verifikasi")
    public String daftar(Model model) {
        model.addAttribute("antrean", service.antrean());
        return "admin/verifikasi/list";
    }

    @GetMapping("/admin/verifikasi/{id}")
    public String detail(@PathVariable int id, Model model) {
        model.addAttribute("r", service.rincian(id));
        return "admin/verifikasi/detail";
    }

    @PostMapping("/admin/verifikasi/{id}/setuju")
    public String setuju(@AuthenticationPrincipal AppUserDetails admin, @PathVariable int id,
                         @RequestParam(required = false) String catatan, RedirectAttributes ra) {
        return proses(id, ra, "Pembayaran disetujui. Kursi terjual dan e-ticket diterbitkan.",
                () -> service.setujui(id, admin.getId(), catatan));
    }

    @PostMapping("/admin/verifikasi/{id}/tolak")
    public String tolak(@AuthenticationPrincipal AppUserDetails admin, @PathVariable int id,
                        @RequestParam(required = false) String catatan, RedirectAttributes ra) {
        return proses(id, ra, "Pembayaran ditolak. Kursi dilepas.",
                () -> service.tolak(id, admin.getId(), catatan));
    }

    private String proses(int id, RedirectAttributes ra, String pesanSukses, Runnable aksi) {
        try {
            aksi.run();
            ra.addFlashAttribute("pesan", pesanSukses);
        } catch (KeputusanTidakValidException | KeputusanSudahDiambilException
                 | FinalisasiTidakDapatDilakukanException e) {
            ra.addFlashAttribute("galat", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            ra.addFlashAttribute("galat", "Sistem sedang sibuk. Silakan coba lagi.");
        }
        return "redirect:/admin/verifikasi/" + id;
    }
}
