package com.konser.ticketing.verifikasi.service;

import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.SumberFinalisasi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pembayaran.service.HasilFinalisasi;
import com.konser.ticketing.pembayaran.service.TransaksiFinalisasi;
import com.konser.ticketing.pembayaran.service.TransaksiTidakDitemukanException;
import com.konser.ticketing.verifikasi.model.Keputusan;
import com.konser.ticketing.verifikasi.repository.VerifikasiRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Satu keputusan admin = satu transaksi database: finalisasi() dan baris log_verifikasi berhasil bersama
 * atau dibatalkan bersama. finalisasi() sendiri mengunci kursi, pemesanan, lalu transaksi, sehingga dua admin
 * yang menekan bersamaan diserialkan: yang kedua melihat transaksi sudah final dan ditolak.
 */
@Component
public class VerifikasiTx {

    private final TransaksiFinalisasi finalisasi;
    private final TransaksiRepository transaksiRepo;
    private final VerifikasiRepository repo;
    private final Clock clock;

    public VerifikasiTx(TransaksiFinalisasi finalisasi, TransaksiRepository transaksiRepo,
                        VerifikasiRepository repo, Clock clock) {
        this.finalisasi = finalisasi;
        this.transaksiRepo = transaksiRepo;
        this.repo = repo;
        this.clock = clock;
    }

    @Transactional
    public void putuskan(int idTransaksi, Keputusan keputusan, int idAdmin, String catatan, String statusGateway) {
        Transaksi t = transaksiRepo.findById(idTransaksi).orElseThrow(TransaksiTidakDitemukanException::new);
        if (t.status() != StatusTransaksi.PERLU_VERIFIKASI) {
            throw new KeputusanSudahDiambilException();
        }
        StatusTransaksi hasil = keputusan == Keputusan.SETUJU ? StatusTransaksi.SUKSES : StatusTransaksi.GAGAL;
        HasilFinalisasi h = finalisasi.finalisasi(idTransaksi, hasil, SumberFinalisasi.ADMIN, catatan, idAdmin, false);
        if (h != HasilFinalisasi.DIPROSES) {
            throw new KeputusanSudahDiambilException();    // admin lain sudah memutuskan sebelum kunci diperoleh
        }
        repo.catatLog(idTransaksi, idAdmin, keputusan, catatan, statusGateway, LocalDateTime.now(clock));
    }
}
