package com.konser.ticketing.pembayaran.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pembayaran.gateway.SimulasiPaymentGateway;
import com.konser.ticketing.pembayaran.gateway.StatusGateway;
import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.service.HasilCallback;
import com.konser.ticketing.pembayaran.service.PembayaranService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Alat bantu pengembangan: berperan sebagai gateway yang mengirim callback ke aplikasi ini.
 * Mematikan: ticketing.gateway.simulator-enabled=false (wajib dimatikan di lingkungan sungguhan).
 */
@Controller
@ConditionalOnProperty(name = "ticketing.gateway.simulator-enabled", havingValue = "true", matchIfMissing = true)
public class SimulasiGatewayController {

    private final PembayaranService service;
    private final GatewaySigner signer;
    private final SimulasiPaymentGateway gateway;

    public SimulasiGatewayController(PembayaranService service, GatewaySigner signer, SimulasiPaymentGateway gateway) {
        this.service = service;
        this.signer = signer;
        this.gateway = gateway;
    }

    @PostMapping("/simulasi-gateway/{referensi}")
    public String kirim(@AuthenticationPrincipal AppUserDetails user, @PathVariable String referensi,
                        @RequestParam String aksi, RedirectAttributes ra) {
        Pembayaran p = service.milikUser(user.getId(), referensi);
        BigDecimal nominal = service.nominal(p.idPemesanan());
        String status = "gagal".equals(aksi) ? "GAGAL" : "SUKSES";
        String payload = CallbackPayload.bangun(referensi, status, nominal);
        String tanda = "signature-salah".equals(aksi) ? "0".repeat(64) : signer.tandatangani(payload);
        try {
            HasilCallback hasil = service.terimaCallback(payload, tanda);
            if ("sukses".equals(aksi)) gateway.catat(referensi, StatusGateway.SUKSES);
            if ("gagal".equals(aksi)) gateway.catat(referensi, StatusGateway.GAGAL);
            ra.addFlashAttribute("pesan", "Callback simulasi terkirim (" + aksi + "). Hasil: " + hasil.name() + ".");
        } catch (PessimisticLockingFailureException e) {
            ra.addFlashAttribute("galat", "Sistem sedang sibuk. Silakan coba lagi.");
        }
        return "redirect:/pesanan/" + p.idPemesanan();
    }
}
