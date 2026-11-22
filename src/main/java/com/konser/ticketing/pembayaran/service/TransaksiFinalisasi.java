package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.ETicketRepository;
import com.konser.ticketing.pembayaran.repository.PembayaranRepository;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;
import com.konser.ticketing.pemesanan.service.PemesananTidakDitemukanException;
import com.konser.ticketing.promo.service.PromoService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * SATU-SATUNYA tempat perubahan akhir transaksi (aturan 4): dipakai callback gateway, kedaluwarsa,
 * dan keputusan admin. Satu method = satu transaksi database.
 *
 * Urutan kunci: kursi (id naik) -> pemesanan -> transaksi (sama dengan pemesanan dan pembatalan).
 */
@Component
public class TransaksiFinalisasi {

    static final int PANJANG_ALASAN = 100;

    private final TransaksiRepository transaksiRepo;
    private final PembayaranRepository pembayaranRepo;
    private final PemesananRepository pemesananRepo;
    private final KursiPesananRepository kursiRepo;
    private final ETicketRepository eTicketRepo;
    private final PromoService promoService;
    private final GeneratorKode generator;
    private final Clock clock;

    public TransaksiFinalisasi(TransaksiRepository transaksiRepo, PembayaranRepository pembayaranRepo,
                               PemesananRepository pemesananRepo, KursiPesananRepository kursiRepo,
                               ETicketRepository eTicketRepo, PromoService promoService,
                               GeneratorKode generator, Clock clock) {
        this.transaksiRepo = transaksiRepo;
        this.pembayaranRepo = pembayaranRepo;
        this.pemesananRepo = pemesananRepo;
        this.kursiRepo = kursiRepo;
        this.eTicketRepo = eTicketRepo;
        this.promoService = promoService;
        this.generator = generator;
        this.clock = clock;
    }

    /**
     * @param hasil                SUKSES, GAGAL, atau PERLU_VERIFIKASI (alasan di parameter catatan)
     * @param idAdmin              hanya untuk sumber ADMIN
     * @param hanyaBilaKedaluwarsa true untuk jalur kedaluwarsa: tidak berbuat apa-apa bila batas waktu belum lewat
     */
    @Transactional
    public HasilFinalisasi finalisasi(int idTransaksi, StatusTransaksi hasil, SumberFinalisasi sumber,
                                      String catatan, Integer idAdmin, boolean hanyaBilaKedaluwarsa) {
        if (hasil == StatusTransaksi.PENDING) {
            throw new IllegalArgumentException("Hasil finalisasi tidak boleh PENDING");
        }
        Transaksi awal = transaksiRepo.findById(idTransaksi).orElseThrow(TransaksiTidakDitemukanException::new);
        List<Integer> ids = pemesananRepo.idKursiByPemesanan(awal.idPemesanan());
        List<KursiBaris> kursi = ids.isEmpty() ? List.of() : kursiRepo.kunciUntukUpdate(ids);
        Pemesanan p = pemesananRepo.findByIdForUpdate(awal.idPemesanan())
                .orElseThrow(PemesananTidakDitemukanException::new);
        Transaksi t = transaksiRepo.findByIdForUpdate(idTransaksi).orElseThrow(TransaksiTidakDitemukanException::new);
        LocalDateTime sekarang = LocalDateTime.now(clock);

        switch (t.status()) {
            case SUKSES:
                return HasilFinalisasi.DIABAIKAN;                       // callback duplikat
            case GAGAL:
                if (hasil == StatusTransaksi.SUKSES && sumber == SumberFinalisasi.GATEWAY) {
                    // pembayaran masuk setelah transaksi dinyatakan gagal/kedaluwarsa: admin yang memutuskan
                    tandaiPerluVerifikasi(t, "Pembayaran diterima setelah transaksi gagal atau kedaluwarsa");
                    return HasilFinalisasi.PERLU_VERIFIKASI;
                }
                if (sumber == SumberFinalisasi.ADMIN) {
                    throw new FinalisasiTidakDapatDilakukanException("Transaksi sudah final dan tidak dapat diproses ulang.");
                }
                return HasilFinalisasi.DIABAIKAN;
            case PERLU_VERIFIKASI:
                if (sumber != SumberFinalisasi.ADMIN) {
                    return HasilFinalisasi.DIABAIKAN;                   // sudah menunggu admin
                }
                break;                                                  // keputusan admin diterapkan di bawah
            default:
                break;                                                  // PENDING
        }

        if (hanyaBilaKedaluwarsa && !adaYangKedaluwarsa(kursi, sekarang)) {
            return HasilFinalisasi.DIABAIKAN;
        }
        if (hasil == StatusTransaksi.PERLU_VERIFIKASI) {
            tandaiPerluVerifikasi(t, catatan);
            return HasilFinalisasi.PERLU_VERIFIKASI;
        }
        if (hasil == StatusTransaksi.SUKSES) {
            if (!bisaDijual(p, kursi, ids)) {
                if (sumber == SumberFinalisasi.ADMIN) {
                    throw new FinalisasiTidakDapatDilakukanException(
                            "Kursi sudah tidak dapat dijual untuk pesanan ini. Lakukan pengembalian dana secara manual.");
                }
                tandaiPerluVerifikasi(t, "Kursi sudah tidak ditahan untuk pesanan ini");
                return HasilFinalisasi.PERLU_VERIFIKASI;
            }
            sukseskan(t, p, ids, sumber, idAdmin, catatan, sekarang);
        } else {
            gagalkan(t, p, ids, sumber, idAdmin, catatan, sekarang);
        }
        return HasilFinalisasi.DIPROSES;
    }

    private void sukseskan(Transaksi t, Pemesanan p, List<Integer> ids, SumberFinalisasi sumber,
                           Integer idAdmin, String catatan, LocalDateTime sekarang) {
        kursiRepo.tandaiTerjual(ids);
        if (p.status() == StatusPesanan.DIBATALKAN && p.idPromo() != null) {
            promoService.pakaiKuota(p.idPromo()); // kuota sempat dikembalikan saat batal; hasilnya tidak menghalangi
        }
        pemesananRepo.ubahStatus(p.idPemesanan(), StatusPesanan.DIBAYAR);
        pembayaranRepo.ubahStatus(p.idPemesanan(), StatusBayar.SUKSES, sekarang);
        transaksiRepo.tandai(t.idTransaksi(), StatusTransaksi.SUKSES, null, sumber, idAdmin, catatan, sekarang);
        for (int idKursi : ids) {
            eTicketRepo.insert(t.idTransaksi(), idKursi, generator.kodeTiket(), sekarang);
        }
    }

    private void gagalkan(Transaksi t, Pemesanan p, List<Integer> ids, SumberFinalisasi sumber,
                          Integer idAdmin, String catatan, LocalDateTime sekarang) {
        if (p.status() == StatusPesanan.MENUNGGU_PEMBAYARAN) {
            // hanya melepas kursi yang memang masih ditahan pesanan ini; bila pesanan sudah batal, kursinya
            // mungkin sudah dipesan orang lain dan tidak boleh disentuh
            kursiRepo.lepas(ids);
            pemesananRepo.ubahStatus(p.idPemesanan(), StatusPesanan.DIBATALKAN);
            if (p.idPromo() != null) {
                promoService.kembalikanKuota(p.idPromo());
            }
        }
        pembayaranRepo.ubahStatus(p.idPemesanan(), StatusBayar.GAGAL, null);
        transaksiRepo.tandai(t.idTransaksi(), StatusTransaksi.GAGAL, null, sumber, idAdmin, catatan, sekarang);
    }

    private void tandaiPerluVerifikasi(Transaksi t, String alasan) {
        String ringkas = alasan == null ? null
                : alasan.length() > PANJANG_ALASAN ? alasan.substring(0, PANJANG_ALASAN) : alasan;
        transaksiRepo.tandai(t.idTransaksi(), StatusTransaksi.PERLU_VERIFIKASI, ringkas,
                SumberFinalisasi.GATEWAY, null, null, null);
    }

    private static boolean adaYangKedaluwarsa(List<KursiBaris> kursi, LocalDateTime sekarang) {
        return kursi.stream().anyMatch(k -> k.status() == StatusKursi.PENDING
                && k.lockedUntil() != null && !k.lockedUntil().isAfter(sekarang));
    }

    /**
     * Kursi boleh dijual bila masih ditahan pesanan ini (Pending), atau pesanannya sudah dibatalkan
     * tetapi seluruh kursinya masih Tersedia (belum diambil orang lain).
     */
    private static boolean bisaDijual(Pemesanan p, List<KursiBaris> kursi, List<Integer> ids) {
        if (ids.isEmpty() || kursi.size() != ids.size()) {
            return false;
        }
        if (p.status() == StatusPesanan.MENUNGGU_PEMBAYARAN) {
            return kursi.stream().allMatch(k -> k.status() == StatusKursi.PENDING);
        }
        if (p.status() == StatusPesanan.DIBATALKAN) {
            return kursi.stream().allMatch(k -> k.status() == StatusKursi.TERSEDIA);
        }
        return false;
    }
}
