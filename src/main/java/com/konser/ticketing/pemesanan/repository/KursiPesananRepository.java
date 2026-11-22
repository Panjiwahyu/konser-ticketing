package com.konser.ticketing.pemesanan.repository;

import com.konser.ticketing.pemesanan.model.KursiBaris;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Operasi kursi untuk pemesanan.
 * ATURAN URUTAN KUNCI (seluruh aplikasi): kunci kursi dengan id NAIK lebih dulu, baru baris lain
 * (promo, pemesanan). Urutan yang sama di semua transaksi mencegah deadlock.
 */
public interface KursiPesananRepository {

    /** SELECT ... FOR UPDATE terurut id naik. Hanya boleh dipanggil di dalam transaksi. */
    List<KursiBaris> kunciUntukUpdate(List<Integer> idKursi);

    /** Kursi menjadi Terjual (pembayaran sukses) dan batas kunci dihapus. */
    void tandaiTerjual(List<Integer> idKursi);

    void tandaiPending(List<Integer> idKursi, LocalDateTime sampai);

    /** Mengembalikan kursi menjadi Tersedia dan menghapus batas kunci. */
    void lepas(List<Integer> idKursi);

    List<KursiBaris> daftarByTiket(int idTiket);

    /** Pesanan Menunggu Pembayaran yang punya kursi Pending dengan batas kunci sudah lewat
     * (transaksi yang sudah Perlu Verifikasi tidak ikut: menunggu keputusan admin). */
    List<Integer> idPemesananKedaluwarsa(LocalDateTime sekarang);
}
