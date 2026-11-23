package com.konser.ticketing.verifikasi.service;

import com.konser.ticketing.common.util.CobaUlang;
import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.pembayaran.gateway.PaymentGateway;
import com.konser.ticketing.pembayaran.gateway.StatusGateway;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.service.FinalisasiTidakDapatDilakukanException;
import com.konser.ticketing.pembayaran.service.TransaksiTidakDitemukanException;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.verifikasi.dto.AntrianTampil;
import com.konser.ticketing.verifikasi.dto.RincianVerifikasi;
import com.konser.ticketing.verifikasi.model.BarisVerifikasi;
import com.konser.ticketing.verifikasi.model.Keputusan;
import com.konser.ticketing.verifikasi.repository.VerifikasiRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VerifikasiService {

    /** Sama dengan panjang kolom catatan pada transaksi dan log. */
    public static final int PANJANG_CATATAN = 100;

    private final VerifikasiRepository repo;
    private final TransaksiRepository transaksiRepo;
    private final VerifikasiTx tx;
    private final PaymentGateway gateway;

    public VerifikasiService(VerifikasiRepository repo, TransaksiRepository transaksiRepo, VerifikasiTx tx,
                             PaymentGateway gateway) {
        this.repo = repo;
        this.transaksiRepo = transaksiRepo;
        this.tx = tx;
        this.gateway = gateway;
    }

    public List<AntrianTampil> antrean() {
        return repo.antrean().stream().map(b -> new AntrianTampil(b.idTransaksi(), b.idPemesanan(),
                b.namaPelanggan(), b.namaKonser(), b.kursi(), Tampilan.rupiah(b.total()),
                b.alasan() == null ? "-" : b.alasan(), Tampilan.tanggal(b.tanggal()))).toList();
    }

    public RincianVerifikasi rincian(int idTransaksi) {
        BarisVerifikasi b = repo.rincian(idTransaksi).orElseThrow(TransaksiTidakDitemukanException::new);
        StatusGateway sg = gateway.queryStatus(b.referensi());
        List<RincianVerifikasi.Keputusan> log = repo.logUntuk(idTransaksi).stream()
                .map(l -> new RincianVerifikasi.Keputusan(l.namaAdmin(), l.keputusan().dbValue(),
                        l.catatan() == null ? "-" : l.catatan(), l.statusGateway() == null ? "-" : l.statusGateway(),
                        Tampilan.tanggal(l.waktu())))
                .toList();
        return new RincianVerifikasi(b.idTransaksi(), b.idPemesanan(), b.namaPelanggan(), b.emailPelanggan(),
                b.namaKonser(), b.kursi(), b.jumlah(), Tampilan.rupiah(b.total()), b.metode(), b.referensi(),
                b.status().dbValue(), b.statusPesanan().dbValue(), b.alasan() == null ? "-" : b.alasan(),
                Tampilan.tanggal(b.tanggal()), labelGateway(sg), kelasGateway(sg),
                b.status() == StatusTransaksi.PERLU_VERIFIKASI, b.statusPesanan() == StatusPesanan.DIBATALKAN, log);
    }

    /** Menyetujui: transaksi menjadi Sukses, kursi terjual, e-ticket terbit. */
    public void setujui(int idTransaksi, int idAdmin, String catatan) {
        putuskan(idTransaksi, Keputusan.SETUJU, idAdmin, bersihkan(catatan));
    }

    /** Menolak: transaksi menjadi Gagal dan kursi dilepas. Catatan wajib. */
    public void tolak(int idTransaksi, int idAdmin, String catatan) {
        String c = bersihkan(catatan);
        if (c == null) {
            throw new KeputusanTidakValidException("Catatan wajib diisi saat menolak pembayaran.");
        }
        putuskan(idTransaksi, Keputusan.TOLAK, idAdmin, c);
    }

    private void putuskan(int idTransaksi, Keputusan keputusan, int idAdmin, String catatan) {
        if (catatan != null && catatan.length() > PANJANG_CATATAN) {
            throw new KeputusanTidakValidException("Catatan paling banyak " + PANJANG_CATATAN + " karakter.");
        }
        BarisVerifikasi b = repo.rincian(idTransaksi).orElseThrow(TransaksiTidakDitemukanException::new);
        // gateway dihubungi DI LUAR transaksi database (jangan menahan kunci saat memanggil pihak luar)
        String statusGateway = labelGateway(gateway.queryStatus(b.referensi()));
        try {
            CobaUlang.jalankan(() -> {
                tx.putuskan(idTransaksi, keputusan, idAdmin, catatan, statusGateway);
                return null;
            });
        } catch (FinalisasiTidakDapatDilakukanException e) {
            // admin yang kalah balapan mendapat pesan "sudah diputuskan", bukan pesan teknis
            boolean masihMenunggu = transaksiRepo.findById(idTransaksi)
                    .map(t -> t.status() == StatusTransaksi.PERLU_VERIFIKASI).orElse(false);
            throw masihMenunggu ? e : new KeputusanSudahDiambilException();
        }
    }

    private static String bersihkan(String catatan) {
        if (catatan == null) return null;
        String c = catatan.strip();
        return c.isEmpty() ? null : c;
    }

    static String labelGateway(StatusGateway s) {
        return switch (s) {
            case BELUM_DIBAYAR -> "Belum dibayar";
            case SUKSES -> "Berhasil";
            case GAGAL -> "Gagal";
            case TIDAK_DITEMUKAN -> "Tidak ditemukan";
        };
    }

    static String kelasGateway(StatusGateway s) {
        return switch (s) {
            case SUKSES -> "b-ok";
            case GAGAL -> "b-err";
            case BELUM_DIBAYAR -> "b-warn";
            case TIDAK_DITEMUKAN -> "b-off";
        };
    }
}
