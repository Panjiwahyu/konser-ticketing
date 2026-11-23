package com.konser.ticketing.pemesanan.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.pemesanan.dto.HasilPemesanan;
import com.konser.ticketing.pemesanan.dto.PetaKursi;
import com.konser.ticketing.pemesanan.service.KursiTidakTersediaException;
import com.konser.ticketing.pemesanan.service.PemesananQuery;
import com.konser.ticketing.pemesanan.service.PemesananService;
import com.konser.ticketing.pemesanan.service.PemesananTidakValidException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class PemesananController {

    private final PemesananService service;
    private final PemesananQuery query;
    private final boolean simulator;

    public PemesananController(PemesananService service, PemesananQuery query,
                               @Value("${ticketing.gateway.simulator-enabled:true}") boolean simulator) {
        this.service = service;
        this.query = query;
        this.simulator = simulator;
    }

    /** Tombol simulasi gateway pada halaman pesanan (hanya tampil bila simulator aktif). */
    public record AksiSimulasi(String kode, String label) {
    }

    private static final List<AksiSimulasi> AKSI = List.of(
            new AksiSimulasi("sukses", "Bayar berhasil"),
            new AksiSimulasi("gagal", "Bayar gagal"),
            new AksiSimulasi("signature-salah", "Callback dengan signature salah"));

    @GetMapping("/konser/{idKonser}/tiket/{idTiket}/kursi")
    public String petaKursi(@PathVariable int idKonser, @PathVariable int idTiket,
                            @RequestParam(required = false) Integer jumlah, Model model) {
        PetaKursi peta = query.petaKursi(idKonser, idTiket);
        model.addAttribute("peta", peta);
        // jumlah dari halaman detail konser; 0 berarti bebas (sampai batas maksimum)
        int batas = Math.min(peta.maksKursi(), peta.tersedia());
        model.addAttribute("jumlah", jumlah == null ? 0 : Math.max(1, Math.min(jumlah, Math.max(1, batas))));
        return "kursi/pilih";
    }

    @PostMapping("/pesanan")
    public String buat(@AuthenticationPrincipal AppUserDetails user,
                       @RequestParam int idKonser, @RequestParam int idTiket,
                       @RequestParam(name = "kursi", required = false) List<Integer> kursi,
                       @RequestParam(required = false) String promo, RedirectAttributes ra) {
        try {
            HasilPemesanan hasil = service.buatPesanan(user.getId(), idTiket, kursi, promo);
            if (hasil.pesanPromo() != null) {
                ra.addFlashAttribute(hasil.promoDipakai() ? "pesan" : "galat", hasil.pesanPromo());
            }
            return "redirect:/pesanan/" + hasil.idPemesanan();
        } catch (KursiTidakTersediaException | PemesananTidakValidException e) {
            ra.addFlashAttribute("galat", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            ra.addFlashAttribute("galat", "Sistem sedang sibuk. Silakan coba lagi.");
        }
        return "redirect:/konser/" + idKonser + "/tiket/" + idTiket + "/kursi";
    }

    @GetMapping("/pesanan/{id}")
    public String lihat(@AuthenticationPrincipal AppUserDetails user, @PathVariable int id, Model model) {
        model.addAttribute("p", query.lihat(user.getId(), id));
        model.addAttribute("simulator", simulator);
        model.addAttribute("aksiSimulasi", AKSI);
        return "pesanan/detail";
    }

    @PostMapping("/pesanan/{id}/batal")
    public String batal(@AuthenticationPrincipal AppUserDetails user, @PathVariable int id, RedirectAttributes ra) {
        try {
            boolean ok = service.batalkan(user.getId(), id);
            ra.addFlashAttribute(ok ? "pesan" : "galat",
                    ok ? "Pesanan dibatalkan. Kursi dikembalikan." : "Pesanan ini tidak dapat dibatalkan.");
        } catch (PemesananTidakValidException e) {
            ra.addFlashAttribute("galat", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            ra.addFlashAttribute("galat", "Sistem sedang sibuk. Silakan coba lagi.");
        }
        return "redirect:/pesanan/" + id;
    }
}
