package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.pemesanan.dto.RiwayatTampil;
import com.konser.ticketing.pemesanan.model.BarisRiwayat;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.RiwayatPesananRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RiwayatService {

    static final int BATAS = 100;

    private final RiwayatPesananRepository repo;

    public RiwayatService(RiwayatPesananRepository repo) {
        this.repo = repo;
    }

    /** Riwayat pesanan milik pengguna, terbaru dulu. */
    public List<RiwayatTampil> riwayat(int idUser) {
        return repo.byUser(idUser, BATAS).stream().map(RiwayatService::tampil).toList();
    }

    static RiwayatTampil tampil(BarisRiwayat b) {
        boolean verifikasi = b.status() == StatusPesanan.MENUNGGU_PEMBAYARAN && "Perlu Verifikasi".equals(b.statusTransaksi());
        String status = verifikasi ? "Menunggu Verifikasi" : b.status().dbValue();
        String badge = switch (b.status()) {
            case DIBAYAR -> "b-ok";
            case DIBATALKAN -> "b-err";
            case MENUNGGU_PEMBAYARAN -> verifikasi ? "b-info" : "b-warn";
        };
        return new RiwayatTampil(b.idPemesanan(), b.namaKonser(), Tampilan.tanggal(b.tanggalKonser()), b.jumlah(),
                Tampilan.rupiah(b.total()), status, badge,
                b.statusTransaksi() == null ? "-" : b.statusTransaksi(), Tampilan.tanggal(b.dibuat()),
                b.status() == StatusPesanan.DIBAYAR);
    }
}
