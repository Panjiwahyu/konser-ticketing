package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.model.StatusBayar;
import com.konser.ticketing.pembayaran.repository.PembayaranRepository;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.model.KursiBaris;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;
import com.konser.ticketing.pemesanan.service.PemesananTidakDitemukanException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Transaksi database untuk memulai pembayaran. Urutan kunci: kursi (id naik) -> pemesanan. */
@Component
public class PembayaranTx {

    public static final Set<String> METODE = Set.of("QRIS", "Virtual Account");

    private final PemesananRepository pemesananRepo;
    private final KursiPesananRepository kursiRepo;
    private final PembayaranRepository pembayaranRepo;
    private final TransaksiRepository transaksiRepo;
    private final GeneratorKode generator;
    private final Clock clock;

    public PembayaranTx(PemesananRepository pemesananRepo, KursiPesananRepository kursiRepo,
                        PembayaranRepository pembayaranRepo, TransaksiRepository transaksiRepo,
                        GeneratorKode generator, Clock clock) {
        this.pemesananRepo = pemesananRepo;
        this.kursiRepo = kursiRepo;
        this.pembayaranRepo = pembayaranRepo;
        this.transaksiRepo = transaksiRepo;
        this.generator = generator;
        this.clock = clock;
    }

    /**
     * Membuat Pembayaran (Pending) dan Transaksi (Pending) untuk satu pesanan.
     * Dipanggil ulang untuk pesanan yang sama mengembalikan pembayaran yang sudah ada (idempoten).
     */
    @Transactional
    public Pembayaran mulai(int idUser, int idPemesanan, String metode) {
        if (metode == null || !METODE.contains(metode)) {
            throw new PembayaranTidakValidException("Pilih metode pembayaran: QRIS atau Virtual Account.");
        }
        Pemesanan awal = pemesananRepo.findById(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        if (awal.idUser() != idUser) {
            throw new PemesananTidakDitemukanException();
        }
        List<Integer> ids = pemesananRepo.idKursiByPemesanan(idPemesanan);
        List<KursiBaris> kursi = ids.isEmpty() ? List.of() : kursiRepo.kunciUntukUpdate(ids);
        Pemesanan p = pemesananRepo.findByIdForUpdate(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        if (p.status() != StatusPesanan.MENUNGGU_PEMBAYARAN) {
            throw new PembayaranTidakValidException("Pesanan ini sudah tidak menunggu pembayaran.");
        }
        Optional<Pembayaran> ada = pembayaranRepo.findByPemesanan(idPemesanan);
        if (ada.isPresent()) {
            return ada.get();
        }
        LocalDateTime sekarang = LocalDateTime.now(clock);
        boolean lewat = kursi.stream().anyMatch(k -> k.lockedUntil() != null && !k.lockedUntil().isAfter(sekarang));
        if (lewat) {
            throw new PembayaranTidakValidException("Batas waktu pembayaran sudah habis. Silakan pesan ulang.");
        }
        String referensi = generator.referensi(idPemesanan, sekarang.toLocalDate());
        Pembayaran baru = new Pembayaran(null, idPemesanan, metode, referensi, StatusBayar.PENDING, null);
        int id = pembayaranRepo.insert(baru);
        transaksiRepo.insertPending(idPemesanan, sekarang);
        return new Pembayaran(id, idPemesanan, metode, referensi, StatusBayar.PENDING, null);
    }
}
