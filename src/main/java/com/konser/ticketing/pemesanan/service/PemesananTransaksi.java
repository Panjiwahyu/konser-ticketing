package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import com.konser.ticketing.concert.service.KonserTidakDitemukanException;
import com.konser.ticketing.concert.service.TiketTidakDitemukanException;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.dto.HasilPemesanan;
import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;
import com.konser.ticketing.promo.dto.HasilPromo;
import com.konser.ticketing.promo.service.PromoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Satu method = satu transaksi database. Dipisah dari PemesananService supaya retry deadlock
 * (di PemesananService) membungkus transaksi ini dari luar: tiap percobaan adalah transaksi baru.
 *
 * Urutan kunci di SEMUA method: kursi (id naik) -> pemesanan -> promo.
 */
@Component
public class PemesananTransaksi {

    private final PemesananRepository pemesananRepo;
    private final KursiPesananRepository kursiRepo;
    private final TiketRepository tiketRepo;
    private final KonserRepository konserRepo;
    private final PromoService promoService;
    private final TransaksiRepository transaksiRepo;
    private final Clock clock;
    private final int menitTahan;
    private final int maksKursi;

    public PemesananTransaksi(PemesananRepository pemesananRepo, KursiPesananRepository kursiRepo,
                              TiketRepository tiketRepo, KonserRepository konserRepo, PromoService promoService,
                              TransaksiRepository transaksiRepo, Clock clock,
                              @Value("${ticketing.hold-minutes:10}") int menitTahan,
                              @Value("${ticketing.max-seats-per-order:6}") int maksKursi) {
        this.pemesananRepo = pemesananRepo;
        this.kursiRepo = kursiRepo;
        this.tiketRepo = tiketRepo;
        this.konserRepo = konserRepo;
        this.promoService = promoService;
        this.transaksiRepo = transaksiRepo;
        this.clock = clock;
        this.menitTahan = menitTahan;
        this.maksKursi = maksKursi;
    }

    @Transactional
    public HasilPemesanan buat(int idUser, int idTiket, List<Integer> idKursi, String kodePromo) {
        // 1. validasi murni (belum ada kunci, belum ada tulis)
        List<Integer> ids = (idKursi == null ? List.<Integer>of() : idKursi).stream()
                .filter(Objects::nonNull).distinct().sorted().toList();
        if (ids.isEmpty()) {
            throw new PemesananTidakValidException("Pilih minimal satu kursi.");
        }
        if (ids.size() > maksKursi) {
            throw new PemesananTidakValidException("Maksimal " + maksKursi + " kursi per pesanan.");
        }
        Tiket tiket = tiketRepo.findById(idTiket).orElseThrow(TiketTidakDitemukanException::new);
        Konser konser = konserRepo.findById(tiket.idKonser()).orElseThrow(KonserTidakDitemukanException::new);
        if (konser.status() != StatusKonser.AKTIF) {
            throw new KonserTidakDitemukanException();
        }
        LocalDateTime sekarang = LocalDateTime.now(clock);
        if (!konser.tanggal().isAfter(sekarang)) {
            throw new PemesananTidakValidException("Konser ini sudah berlangsung.");
        }

        // 2. kunci baris kursi, urutan id naik, lalu periksa keadaan TERBARU dari database
        List<KursiBaris> kursi = kursiRepo.kunciUntukUpdate(ids);
        if (kursi.size() != ids.size() || kursi.stream().anyMatch(k -> k.idTiket() != idTiket)) {
            throw new PemesananTidakValidException("Kursi yang dipilih tidak valid.");
        }
        List<String> tidakTersedia = kursi.stream()
                .filter(k -> k.status() != StatusKursi.TERSEDIA).map(KursiBaris::nomor).toList();
        if (!tidakTersedia.isEmpty()) {
            throw new KursiTidakTersediaException(tidakTersedia);
        }

        // 3. harga dan promo (kuota promo dikurangi atomik; kalah balapan = lanjut tanpa promo)
        BigDecimal subtotal = tiket.harga().multiply(BigDecimal.valueOf(ids.size()));
        HasilPromo hp = promoService.cekPromo(kodePromo, subtotal);
        Integer idPromo = null;
        BigDecimal potongan = BigDecimal.ZERO.setScale(2);
        String pesanPromo = hp.pesan();
        if (hp.valid()) {
            if (promoService.pakaiKuota(hp.promo().idPromo())) {
                idPromo = hp.promo().idPromo();
                potongan = hp.potongan();
            } else {
                pesanPromo = "Kuota promo " + hp.promo().kode() + " sudah habis. Pesanan dibuat tanpa potongan.";
            }
        }
        BigDecimal total = subtotal.subtract(potongan);

        // 4. tulis
        int idPemesanan = pemesananRepo.insert(new Pemesanan(null, idUser, idPromo, ids.size(),
                subtotal, potongan, total, StatusPesanan.MENUNGGU_PEMBAYARAN, sekarang));
        for (KursiBaris k : kursi) {
            pemesananRepo.insertDetail(idPemesanan, k.idKursi(), tiket.harga());
        }
        kursiRepo.tandaiPending(ids, sekarang.plusMinutes(menitTahan));
        return new HasilPemesanan(idPemesanan, idPromo != null, pesanPromo);
    }

    /**
     * Membatalkan pesanan Menunggu Pembayaran dan melepas kursinya.
     *
     * @param idPemilik            bila tidak null, pesanan harus milik user ini (kalau bukan: 404)
     * @param hanyaBilaKedaluwarsa true untuk scheduler: batal hanya bila batas kunci sudah lewat
     * @return true bila benar-benar dibatalkan; false bila sudah dibayar/dibatalkan atau belum kedaluwarsa
     */
    @Transactional
    public boolean batalkan(int idPemesanan, Integer idPemilik, boolean hanyaBilaKedaluwarsa) {
        Pemesanan awal = pemesananRepo.findById(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        if (idPemilik != null && awal.idUser() != idPemilik) {
            throw new PemesananTidakDitemukanException();
        }
        // kursi dulu (id naik), baru baris pemesanan: urutan yang sama dengan buat()
        List<Integer> ids = pemesananRepo.idKursiByPemesanan(idPemesanan);
        List<KursiBaris> kursi = ids.isEmpty() ? List.of() : kursiRepo.kunciUntukUpdate(ids);
        Pemesanan p = pemesananRepo.findByIdForUpdate(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        if (p.status() != StatusPesanan.MENUNGGU_PEMBAYARAN) {
            return false;
        }
        // Pesanan yang sudah punya transaksi berjalan dibatalkan lewat finalisasi, bukan di sini
        Transaksi berjalan = transaksiRepo.findByPemesanan(idPemesanan).orElse(null);
        boolean punyaTransaksiAktif = berjalan != null && (berjalan.status() == StatusTransaksi.PENDING
                || berjalan.status() == StatusTransaksi.PERLU_VERIFIKASI);
        if (punyaTransaksiAktif) {
            if (idPemilik != null) {
                throw new PemesananTidakValidException(
                        "Pesanan ini sudah masuk proses pembayaran dan tidak dapat dibatalkan. "
                                + "Kursi dilepas otomatis bila batas waktu terlewati.");
            }
            return false;
        }
        LocalDateTime sekarang = LocalDateTime.now(clock);
        if (hanyaBilaKedaluwarsa) {
            boolean kedaluwarsa = kursi.stream().anyMatch(k -> k.status() == StatusKursi.PENDING
                    && k.lockedUntil() != null && !k.lockedUntil().isAfter(sekarang));
            if (!kedaluwarsa) {
                return false;
            }
        }
        kursiRepo.lepas(ids);
        pemesananRepo.ubahStatus(idPemesanan, StatusPesanan.DIBATALKAN);
        if (p.idPromo() != null) {
            promoService.kembalikanKuota(p.idPromo());
        }
        return true;
    }
}
