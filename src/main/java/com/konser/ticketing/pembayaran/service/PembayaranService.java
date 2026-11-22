package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.common.util.CobaUlang;
import com.konser.ticketing.pembayaran.gateway.CallbackPayload;
import com.konser.ticketing.pembayaran.gateway.GatewaySigner;
import com.konser.ticketing.pembayaran.gateway.InstruksiBayar;
import com.konser.ticketing.pembayaran.gateway.PaymentGateway;
import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.PembayaranRepository;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;
import com.konser.ticketing.pemesanan.service.PemesananTidakDitemukanException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

@Service
public class PembayaranService {

    private static final Logger LOG = LoggerFactory.getLogger(PembayaranService.class);

    private final PembayaranTx tx;
    private final TransaksiService transaksiService;
    private final PaymentGateway gateway;
    private final GatewaySigner signer;
    private final PembayaranRepository pembayaranRepo;
    private final TransaksiRepository transaksiRepo;
    private final PemesananRepository pemesananRepo;

    public PembayaranService(PembayaranTx tx, TransaksiService transaksiService, PaymentGateway gateway,
                             GatewaySigner signer, PembayaranRepository pembayaranRepo,
                             TransaksiRepository transaksiRepo, PemesananRepository pemesananRepo) {
        this.tx = tx;
        this.transaksiService = transaksiService;
        this.gateway = gateway;
        this.signer = signer;
        this.pembayaranRepo = pembayaranRepo;
        this.transaksiRepo = transaksiRepo;
        this.pemesananRepo = pemesananRepo;
    }

    /**
     * Memulai pembayaran: simpan Pembayaran + Transaksi Pending (satu transaksi database),
     * lalu minta instruksi ke gateway di LUAR transaksi (jangan menahan kunci saat memanggil pihak luar).
     */
    public InstruksiBayar mulai(int idUser, int idPemesanan, String metode) {
        Pembayaran p = CobaUlang.jalankan(() -> tx.mulai(idUser, idPemesanan, metode));
        Pemesanan pesanan = pemesananRepo.findById(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        return gateway.createPayment(p.referensiGateway(), pesanan.total(), p.metode());
    }

    /** Instruksi untuk pembayaran yang sudah dimulai (ditampilkan ulang di halaman pesanan). */
    public InstruksiBayar instruksi(Pembayaran p, BigDecimal nominal) {
        return gateway.createPayment(p.referensiGateway(), nominal, p.metode());
    }

    /**
     * Menerima callback gateway. Aturan:
     * - tanda tangan salah: tidak dipercaya, transaksi dialihkan ke Perlu Verifikasi;
     * - nominal tidak sesuai: Perlu Verifikasi;
     * - selain itu finalisasi(hasil, GATEWAY). Callback duplikat/terlambat ditangani finalisasi().
     * Referensi yang tidak dikenal diabaikan (tetap dibalas 200 oleh controller).
     *
     * @throws PayloadTidakValidException bila isi tidak bisa dibaca sama sekali (controller membalas 400)
     */
    public HasilCallback terimaCallback(String payload, String signature) {
        boolean tandaSah = signer.valid(payload, signature);
        Map<String, String> isi = CallbackPayload.urai(payload);
        String referensi = isi.get("referensi");
        if (referensi == null || referensi.isBlank()) {
            throw new PayloadTidakValidException("Referensi tidak ada pada isi callback.");
        }
        Optional<Transaksi> ada = transaksiRepo.findByReferensi(referensi);
        if (ada.isEmpty()) {
            LOG.warn("Callback untuk referensi tidak dikenal diabaikan.");
            return HasilCallback.TIDAK_DIKENAL;
        }
        int idTransaksi = ada.get().idTransaksi();
        if (!tandaSah) {
            return petakan(transaksiService.finalisasi(idTransaksi, StatusTransaksi.PERLU_VERIFIKASI,
                    SumberFinalisasi.GATEWAY, "Signature callback tidak valid", null));
        }
        StatusTransaksi hasil = switch (String.valueOf(isi.get("status")).toUpperCase()) {
            case "SUKSES" -> StatusTransaksi.SUKSES;
            case "GAGAL" -> StatusTransaksi.GAGAL;
            default -> null;
        };
        if (hasil == null) {
            return petakan(transaksiService.finalisasi(idTransaksi, StatusTransaksi.PERLU_VERIFIKASI,
                    SumberFinalisasi.GATEWAY, "Status callback tidak dikenal", null));
        }
        if (hasil == StatusTransaksi.SUKSES && !nominalSesuai(ada.get(), isi.get("nominal"))) {
            return petakan(transaksiService.finalisasi(idTransaksi, StatusTransaksi.PERLU_VERIFIKASI,
                    SumberFinalisasi.GATEWAY, "Nominal pembayaran tidak sesuai", null));
        }
        return petakan(transaksiService.finalisasi(idTransaksi, hasil, SumberFinalisasi.GATEWAY, null, null));
    }

    /** Pembayaran milik user (untuk simulator). Pesanan orang lain dilaporkan tidak ditemukan. */
    public Pembayaran milikUser(int idUser, String referensi) {
        Pembayaran p = pembayaranRepo.findByReferensi(referensi).orElseThrow(PemesananTidakDitemukanException::new);
        Pemesanan pesanan = pemesananRepo.findById(p.idPemesanan()).orElseThrow(PemesananTidakDitemukanException::new);
        if (pesanan.idUser() != idUser) {
            throw new PemesananTidakDitemukanException();
        }
        return p;
    }

    public BigDecimal nominal(int idPemesanan) {
        return pemesananRepo.findById(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new).total();
    }

    private boolean nominalSesuai(Transaksi t, String nominal) {
        try {
            BigDecimal diterima = new BigDecimal(nominal);
            BigDecimal total = pemesananRepo.findById(t.idPemesanan())
                    .orElseThrow(PemesananTidakDitemukanException::new).total();
            return diterima.compareTo(total) == 0;
        } catch (NumberFormatException | NullPointerException e) {
            return false;
        }
    }

    private static HasilCallback petakan(HasilFinalisasi h) {
        return switch (h) {
            case DIPROSES -> HasilCallback.DIPROSES;
            case DIABAIKAN -> HasilCallback.DUPLIKAT;
            case PERLU_VERIFIKASI -> HasilCallback.PERLU_VERIFIKASI;
        };
    }
}
