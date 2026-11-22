package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.common.util.CobaUlang;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pembayaran.service.TransaksiService;
import com.konser.ticketing.pemesanan.dto.HasilPemesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Pintu masuk pemesanan. Tidak bertransaksi sendiri: tiap percobaan memanggil PemesananTransaksi
 * (satu transaksi), dan deadlock/lock-timeout diulang maksimal 2 kali (AGENTS.md aturan 2).
 */
@Service
public class PemesananService {

    private static final Logger LOG = LoggerFactory.getLogger(PemesananService.class);

    private final PemesananTransaksi tx;
    private final KursiPesananRepository kursiRepo;
    private final TransaksiRepository transaksiRepo;
    private final TransaksiService transaksiService;
    private final Clock clock;

    public PemesananService(PemesananTransaksi tx, KursiPesananRepository kursiRepo, TransaksiRepository transaksiRepo,
                            TransaksiService transaksiService, Clock clock) {
        this.tx = tx;
        this.kursiRepo = kursiRepo;
        this.transaksiRepo = transaksiRepo;
        this.transaksiService = transaksiService;
        this.clock = clock;
    }

    public HasilPemesanan buatPesanan(int idUser, int idTiket, List<Integer> idKursi, String kodePromo) {
        return denganUlang(() -> tx.buat(idUser, idTiket, idKursi, kodePromo));
    }

    /** Pembatalan oleh pemilik pesanan. False bila pesanan sudah tidak bisa dibatalkan. */
    public boolean batalkan(int idUser, int idPemesanan) {
        return denganUlang(() -> tx.batalkan(idPemesanan, idUser, false));
    }

    /** Dipanggil KursiExpiryScheduler. Mengembalikan jumlah pesanan yang dibatalkan. */
    public int lepasKedaluwarsa() {
        List<Integer> daftar = kursiRepo.idPemesananKedaluwarsa(LocalDateTime.now(clock));
        int dibatalkan = 0;
        for (int id : daftar) {
            try {
                Optional<Transaksi> berjalan = transaksiRepo.findByPemesanan(id);
                StatusTransaksi status = berjalan.map(Transaksi::status).orElse(null);
                if (status == StatusTransaksi.PERLU_VERIFIKASI) {
                    continue;                                   // menunggu keputusan admin
                }
                if (status == StatusTransaksi.PENDING) {
                    // jalur yang sama dengan callback gateway: finalisasi(GAGAL) yang memutuskan
                    if (denganUlang(() -> transaksiService.finalisasiKedaluwarsa(berjalan.get().idTransaksi()))
                            == com.konser.ticketing.pembayaran.service.HasilFinalisasi.DIPROSES) {
                        dibatalkan++;
                    }
                } else if (denganUlang(() -> tx.batalkan(id, null, true))) {
                    dibatalkan++;
                }
            } catch (RuntimeException e) {
                // satu pesanan bermasalah tidak boleh menghentikan yang lain; dicoba lagi pada putaran berikutnya
                LOG.warn("Gagal melepas pesanan kedaluwarsa {}: {}", id, e.toString());
            }
        }
        return dibatalkan;
    }

    private <T> T denganUlang(Supplier<T> kerja) {
        return CobaUlang.jalankan(kerja);
    }
}
