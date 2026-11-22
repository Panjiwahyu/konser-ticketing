package com.konser.ticketing.promo.service;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.promo.dto.HasilPromo;
import com.konser.ticketing.promo.dto.PromoBaris;
import com.konser.ticketing.promo.dto.PromoForm;
import com.konser.ticketing.promo.model.Promo;
import com.konser.ticketing.promo.model.TipeDiskon;
import com.konser.ticketing.promo.repository.PromoRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class PromoService {

    private static final DateTimeFormatter TGL =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"));

    private final PromoRepository repo;
    private final Clock clock;

    public PromoService(PromoRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    // ---------- admin ----------

    public List<PromoBaris> daftar() {
        LocalDate hari = LocalDate.now(clock);
        return repo.findAll().stream().map(p -> keBaris(p, hari)).toList();
    }

    public PromoForm form(int id) {
        Promo p = repo.findById(id).orElseThrow(PromoTidakDitemukanException::new);
        PromoForm f = new PromoForm();
        f.setKode(p.kode());
        f.setTipe(p.tipe());
        f.setNilai(p.nilai());
        f.setBerlakuMulai(p.berlakuMulai());
        f.setBerlakuSampai(p.berlakuSampai());
        f.setKuota(p.kuota());
        return f;
    }

    @Transactional
    public int buat(PromoForm f) {
        Promo baru = keModel(null, f);
        periksa(baru, null);
        try {
            return repo.insert(baru);
        } catch (DuplicateKeyException e) {
            throw new KodePromoDuplikatException();
        }
    }

    @Transactional
    public void ubah(int id, PromoForm f) {
        repo.findById(id).orElseThrow(PromoTidakDitemukanException::new);
        Promo baru = keModel(id, f);
        periksa(baru, id);
        try {
            repo.update(baru);
        } catch (DuplicateKeyException e) {
            throw new KodePromoDuplikatException();
        }
    }

    // ---------- checkout ----------

    /**
     * Mengecek kode promo terhadap subtotal. Kode yang salah, kedaluwarsa atau habis kuotanya
     * tidak melempar galat: hasilnya berisi pesan dan checkout lanjut tanpa potongan.
     */
    public HasilPromo cekPromo(String kode, BigDecimal subtotal) {
        String k = normalisasi(kode);
        if (k.isEmpty()) {
            return HasilPromo.tanpaKode();
        }
        Promo p = repo.findByKode(k).orElse(null);
        if (p == null) {
            return HasilPromo.ditolak("Kode promo tidak ditemukan.");
        }
        LocalDate hari = LocalDate.now(clock);
        if (p.sudahKedaluwarsa(hari)) {
            return HasilPromo.ditolak("Promo " + p.kode() + " sudah kedaluwarsa.");
        }
        if (p.belumBerlaku(hari)) {
            return HasilPromo.ditolak("Promo " + p.kode() + " belum berlaku.");
        }
        if (!p.masihAdaKuota()) {
            return HasilPromo.ditolak("Kuota promo " + p.kode() + " sudah habis.");
        }
        return HasilPromo.berlaku(p, p.hitungDiskon(subtotal));
    }

    /** Dipanggil saat pesanan benar-benar dibuat (tahap berikutnya). False bila kuota keburu habis. */
    @Transactional
    public boolean pakaiKuota(int idPromo) {
        return repo.pakaiKuota(idPromo);
    }

    /** Dipanggil saat pesanan berpromo dibatalkan atau kedaluwarsa. */
    @Transactional
    public void kembalikanKuota(int idPromo) {
        repo.kembalikanKuota(idPromo);
    }

    // ---------- pembantu ----------

    public static String normalisasi(String kode) {
        return kode == null ? "" : kode.trim().toUpperCase();
    }

    private static Promo keModel(Integer id, PromoForm f) {
        return new Promo(id, normalisasi(f.getKode()), f.getTipe(), f.getNilai(),
                f.getBerlakuMulai(), f.getBerlakuSampai(), f.getKuota());
    }

    private void periksa(Promo p, Integer idSendiri) {
        if (p.berlakuSampai().isBefore(p.berlakuMulai())) {
            throw new PromoTidakValidException("berlakuSampai",
                    "Tanggal berakhir tidak boleh sebelum tanggal mulai.");
        }
        if (p.tipe() == TipeDiskon.PERSEN && p.nilai().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new PromoTidakValidException("nilai", "Diskon persen maksimal 100.");
        }
        repo.findByKode(p.kode()).ifPresent(ada -> {
            if (idSendiri == null || !ada.idPromo().equals(idSendiri)) {
                throw new KodePromoDuplikatException();
            }
        });
    }

    private PromoBaris keBaris(Promo p, LocalDate hari) {
        String diskon = p.tipe() == TipeDiskon.PERSEN
                ? p.nilai().stripTrailingZeros().toPlainString() + "%"
                : Tampilan.rupiah(p.nilai());
        String status;
        boolean aktif = false;
        if (p.sudahKedaluwarsa(hari)) {
            status = "Kedaluwarsa";
        } else if (p.belumBerlaku(hari)) {
            status = "Belum berlaku";
        } else if (!p.masihAdaKuota()) {
            status = "Kuota habis";
        } else {
            status = "Aktif";
            aktif = true;
        }
        return new PromoBaris(p.idPromo(), p.kode(), diskon,
                p.berlakuMulai().format(TGL) + " - " + p.berlakuSampai().format(TGL),
                p.kuota() == null ? "Tanpa batas" : String.valueOf(p.kuota()), status, aktif);
    }
}
