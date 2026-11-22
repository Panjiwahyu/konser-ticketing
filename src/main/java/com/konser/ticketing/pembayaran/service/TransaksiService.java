package com.konser.ticketing.pembayaran.service;

import com.konser.ticketing.common.util.CobaUlang;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import org.springframework.stereotype.Service;

/** Pintu masuk finalisasi (dengan retry deadlock). Tidak bertransaksi sendiri. */
@Service
public class TransaksiService {

    private final TransaksiFinalisasi tx;

    public TransaksiService(TransaksiFinalisasi tx) {
        this.tx = tx;
    }

    /** Satu-satunya jalur perubahan akhir transaksi (callback gateway maupun admin). */
    public HasilFinalisasi finalisasi(int idTransaksi, StatusTransaksi hasil, SumberFinalisasi sumber,
                                      String catatan, Integer idAdmin) {
        return CobaUlang.jalankan(() -> tx.finalisasi(idTransaksi, hasil, sumber, catatan, idAdmin, false));
    }

    /** Dipanggil scheduler untuk transaksi Pending yang batas waktunya habis. */
    public HasilFinalisasi finalisasiKedaluwarsa(int idTransaksi) {
        return CobaUlang.jalankan(() -> tx.finalisasi(idTransaksi, StatusTransaksi.GAGAL, SumberFinalisasi.GATEWAY,
                "Batas waktu pembayaran habis", null, true));
    }
}
