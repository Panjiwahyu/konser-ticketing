package com.konser.ticketing.checkout.service;

import com.konser.ticketing.checkout.dto.Ringkasan;
import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import com.konser.ticketing.concert.service.KonserTidakDitemukanException;
import com.konser.ticketing.concert.service.TiketTidakDitemukanException;
import com.konser.ticketing.promo.dto.HasilPromo;
import com.konser.ticketing.promo.service.PromoService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class CheckoutService {

    private final TiketRepository tiketRepo;
    private final KonserRepository konserRepo;
    private final PromoService promoService;

    public CheckoutService(TiketRepository tiketRepo, KonserRepository konserRepo, PromoService promoService) {
        this.tiketRepo = tiketRepo;
        this.konserRepo = konserRepo;
        this.promoService = promoService;
    }

    /** Menghitung ringkasan harga. Belum membuat pesanan dan belum mengunci kursi (tahap berikutnya). */
    public Ringkasan ringkasan(int idTiket, int jumlah, String kodePromo) {
        Tiket tiket = tiketRepo.findById(idTiket).orElseThrow(TiketTidakDitemukanException::new);
        Konser konser = konserRepo.findById(tiket.idKonser()).orElseThrow(KonserTidakDitemukanException::new);
        if (konser.status() != StatusKonser.AKTIF) {
            throw new KonserTidakDitemukanException();
        }

        int sisa = tiketRepo.findByKonser(konser.idKonser()).stream()
                .filter(s -> s.tiket().idTiket().equals(idTiket))
                .mapToInt(s -> s.sisa()).findFirst().orElse(0);
        if (jumlah < 1) {
            throw new CheckoutTidakValidException("Jumlah tiket minimal 1.");
        }
        if (sisa == 0) {
            throw new CheckoutTidakValidException("Kursi kategori " + tiket.kategori() + " sudah habis.");
        }
        if (jumlah > sisa) {
            throw new CheckoutTidakValidException("Sisa kursi kategori " + tiket.kategori() + " hanya " + sisa + ".");
        }

        BigDecimal subtotal = tiket.harga().multiply(BigDecimal.valueOf(jumlah));
        HasilPromo promo = promoService.cekPromo(kodePromo, subtotal);
        BigDecimal total = subtotal.subtract(promo.potongan());

        return new Ringkasan(idTiket, konser.idKonser(), konser.nama(), Tampilan.tanggal(konser.tanggal()),
                konser.lokasi(), tiket.kategori(), Tampilan.rupiah(tiket.harga()), jumlah, sisa,
                Tampilan.rupiah(subtotal), Tampilan.rupiah(promo.potongan()), Tampilan.rupiah(total),
                PromoService.normalisasi(kodePromo), promo.valid(), promo.pesan());
    }
}
