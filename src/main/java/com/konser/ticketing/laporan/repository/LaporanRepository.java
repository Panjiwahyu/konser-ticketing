package com.konser.ticketing.laporan.repository;

import com.konser.ticketing.laporan.model.BarisPenjualan;
import com.konser.ticketing.laporan.model.KonserPilihan;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface LaporanRepository {

    /**
     * Penjualan per konser dan kategori. HANYA transaksi Sukses yang dihitung, berdasarkan waktu pembayaran
     * diterima (finalized_at): {@code dari} termasuk, {@code sampai} tidak termasuk.
     * {@code idKonser} null berarti semua konser.
     */
    List<BarisPenjualan> penjualan(LocalDateTime dari, LocalDateTime sampai, Integer idKonser);

    int jumlahTransaksi(StatusTransaksi status);

    /** Semua konser (untuk saringan), urut nama. */
    List<KonserPilihan> daftarKonser();

    /** Mencatat satu laporan yang dibuat admin (tabel laporan pada DPPL 3.1.2). */
    void catatLaporan(int idAdmin, LocalDate tanggal, LocalDate mulai, LocalDate akhir, BigDecimal totalPenjualan);
}
