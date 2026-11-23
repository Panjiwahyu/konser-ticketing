package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import com.konser.ticketing.concert.service.KonserTidakDitemukanException;
import com.konser.ticketing.concert.service.TiketTidakDitemukanException;
import com.konser.ticketing.pembayaran.gateway.InstruksiBayar;
import com.konser.ticketing.pembayaran.gateway.PaymentGateway;
import com.konser.ticketing.pembayaran.model.Pembayaran;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import com.konser.ticketing.pembayaran.model.Transaksi;
import com.konser.ticketing.pembayaran.repository.PembayaranRepository;
import com.konser.ticketing.pembayaran.repository.TransaksiRepository;
import com.konser.ticketing.pemesanan.dto.KursiTampil;
import com.konser.ticketing.tiket.repository.TiketCetakRepository;
import com.konser.ticketing.pemesanan.dto.PesananTampil;
import com.konser.ticketing.pemesanan.dto.PetaKursi;
import com.konser.ticketing.pemesanan.model.BarisDetail;
import com.konser.ticketing.pemesanan.model.Pemesanan;
import com.konser.ticketing.pemesanan.model.StatusKursi;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.KursiPesananRepository;
import com.konser.ticketing.pemesanan.repository.PemesananRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/** Bagian baca saja (peta kursi dan halaman pesanan). */
@Service
public class PemesananQuery {

    private final PemesananRepository pemesananRepo;
    private final KursiPesananRepository kursiRepo;
    private final TiketRepository tiketRepo;
    private final KonserRepository konserRepo;
    private final PembayaranRepository pembayaranRepo;
    private final TransaksiRepository transaksiRepo;
    private final TiketCetakRepository tiketCetakRepo;
    private final PaymentGateway gateway;
    private final int maksKursi;

    public PemesananQuery(PemesananRepository pemesananRepo, KursiPesananRepository kursiRepo,
                          TiketRepository tiketRepo, KonserRepository konserRepo,
                          PembayaranRepository pembayaranRepo, TransaksiRepository transaksiRepo,
                          TiketCetakRepository tiketCetakRepo, PaymentGateway gateway,
                          @Value("${ticketing.max-seats-per-order:6}") int maksKursi) {
        this.pemesananRepo = pemesananRepo;
        this.kursiRepo = kursiRepo;
        this.tiketRepo = tiketRepo;
        this.konserRepo = konserRepo;
        this.pembayaranRepo = pembayaranRepo;
        this.transaksiRepo = transaksiRepo;
        this.tiketCetakRepo = tiketCetakRepo;
        this.gateway = gateway;
        this.maksKursi = maksKursi;
    }

    public PetaKursi petaKursi(int idKonser, int idTiket) {
        Konser konser = konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new);
        if (konser.status() != StatusKonser.AKTIF) {
            throw new KonserTidakDitemukanException();
        }
        Tiket tiket = tiketRepo.findById(idTiket).orElseThrow(TiketTidakDitemukanException::new);
        if (tiket.idKonser() != idKonser) {
            throw new TiketTidakDitemukanException();
        }
        List<KursiTampil> kursi = kursiRepo.daftarByTiket(idTiket).stream()
                .map(k -> new KursiTampil(k.idKursi(), k.nomor(), k.status() == StatusKursi.TERSEDIA)).toList();
        int tersedia = (int) kursi.stream().filter(KursiTampil::tersedia).count();
        return new PetaKursi(idKonser, idTiket, konser.nama(), tiket.kategori(), Tampilan.rupiah(tiket.harga()),
                maksKursi, tersedia, kursi);
    }

    /** Halaman pesanan milik user. Pesanan orang lain dilaporkan sebagai tidak ditemukan. */
    public PesananTampil lihat(int idUser, int idPemesanan) {
        Pemesanan p = pemesananRepo.findById(idPemesanan).orElseThrow(PemesananTidakDitemukanException::new);
        if (p.idUser() != idUser) {
            throw new PemesananTidakDitemukanException();
        }
        List<BarisDetail> detail = pemesananRepo.detail(idPemesanan);
        if (detail.isEmpty()) {
            throw new PemesananTidakDitemukanException();
        }
        BarisDetail pertama = detail.get(0);
        boolean menunggu = p.status() == StatusPesanan.MENUNGGU_PEMBAYARAN;
        LocalDateTime batas = menunggu ? detail.stream().map(BarisDetail::lockedUntil)
                .filter(t -> t != null).min(LocalDateTime::compareTo).orElse(null) : null;
        Pembayaran bayar = pembayaranRepo.findByPemesanan(idPemesanan).orElse(null);
        Transaksi trx = transaksiRepo.findByPemesanan(idPemesanan).orElse(null);
        PesananTampil.PembayaranTampil tampilBayar = null;
        if (bayar != null && trx != null) {
            InstruksiBayar ins = gateway.createPayment(bayar.referensiGateway(), p.total(), bayar.metode());
            tampilBayar = new PesananTampil.PembayaranTampil(bayar.metode(), bayar.referensiGateway(),
                    ins.label(), ins.isi(), trx.status().dbValue(), trx.alasanVerifikasi(),
                    trx.status() == StatusTransaksi.PENDING, trx.status() == StatusTransaksi.PERLU_VERIFIKASI,
                    trx.status() == StatusTransaksi.GAGAL);
        }
        boolean bisaBayar = menunggu && bayar == null;
        boolean bisaBatal = menunggu && (trx == null || trx.status() == StatusTransaksi.GAGAL);
        List<PesananTampil.TiketTampil> tiketTerbit = p.status() == StatusPesanan.DIBAYAR
                ? tiketCetakRepo.byPemesanan(idPemesanan).stream()
                        .map(t -> new PesananTampil.TiketTampil(t.kode(), t.nomorKursi())).toList()
                : List.of();
        return new PesananTampil(p.idPemesanan(), p.status().dbValue(), menunggu,
                p.status() == StatusPesanan.DIBATALKAN, p.status() == StatusPesanan.DIBAYAR,
                pertama.namaKonser(), Tampilan.tanggal(pertama.tanggal()), pertama.lokasi(), pertama.kategori(),
                detail.stream().map(BarisDetail::nomor).toList(), Tampilan.rupiah(pertama.harga()), p.jumlah(),
                Tampilan.rupiah(p.subtotal()), Tampilan.rupiah(p.potongan()), Tampilan.rupiah(p.total()),
                batas == null ? null : Tampilan.tanggal(batas),
                bisaBayar, bisaBatal, tampilBayar, tiketTerbit);
    }
}
