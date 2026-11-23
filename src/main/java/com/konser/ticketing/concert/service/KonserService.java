package com.konser.ticketing.concert.service;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.concert.dto.Halaman;
import com.konser.ticketing.concert.dto.KonserDetail;
import com.konser.ticketing.concert.dto.KonserForm;
import com.konser.ticketing.concert.dto.KonserItem;
import com.konser.ticketing.concert.dto.TiketEditForm;
import com.konser.ticketing.concert.dto.TiketForm;
import com.konser.ticketing.concert.dto.TiketItem;
import com.konser.ticketing.concert.model.Konser;
import com.konser.ticketing.concert.model.KonserRingkasan;
import com.konser.ticketing.concert.model.StatusKonser;
import com.konser.ticketing.concert.model.Tiket;
import com.konser.ticketing.concert.model.TiketStok;
import com.konser.ticketing.concert.repository.KonserRepository;
import com.konser.ticketing.concert.repository.KursiRepository;
import com.konser.ticketing.concert.repository.TiketRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class KonserService {

    public static final int UKURAN_HALAMAN_PUBLIK = 6;
    public static final int UKURAN_HALAMAN_ADMIN = 10;

    private final KonserRepository konserRepo;
    private final TiketRepository tiketRepo;
    private final KursiRepository kursiRepo;
    private final Clock clock;

    public KonserService(KonserRepository konserRepo, TiketRepository tiketRepo,
                         KursiRepository kursiRepo, Clock clock) {
        this.konserRepo = konserRepo;
        this.tiketRepo = tiketRepo;
        this.kursiRepo = kursiRepo;
        this.clock = clock;
    }

    // ---------- pelanggan ----------

    @Transactional(readOnly = true)
    public Halaman<KonserItem> daftarPublik(String kataKunci, int halaman) {
        int total = konserRepo.hitungAktif(kataKunci);
        int totalHalaman = Math.max(1, (int) Math.ceil(total / (double) UKURAN_HALAMAN_PUBLIK));
        int h = Math.min(Math.max(1, halaman), totalHalaman);
        List<KonserItem> item = konserRepo
                .cariAktif(kataKunci, UKURAN_HALAMAN_PUBLIK, (h - 1) * UKURAN_HALAMAN_PUBLIK)
                .stream().map(KonserService::keItem).toList();
        return new Halaman<>(item, h, totalHalaman, total);
    }

    @Transactional(readOnly = true)
    public KonserDetail detailPublik(int idKonser) {
        Konser k = konserRepo.findById(idKonser)
                .filter(x -> x.status() == StatusKonser.AKTIF)
                .orElseThrow(KonserTidakDitemukanException::new);
        return keDetail(k);
    }

    // ---------- admin ----------

    @Transactional(readOnly = true)
    public Halaman<KonserItem> daftarAdmin(int halaman) {
        int total = konserRepo.hitungSemua();
        int totalHalaman = Math.max(1, (int) Math.ceil(total / (double) UKURAN_HALAMAN_ADMIN));
        int h = Math.min(Math.max(1, halaman), totalHalaman);
        List<KonserItem> item = konserRepo
                .semua(UKURAN_HALAMAN_ADMIN, (h - 1) * UKURAN_HALAMAN_ADMIN)
                .stream().map(KonserService::keItem).toList();
        return new Halaman<>(item, h, totalHalaman, total);
    }

    @Transactional(readOnly = true)
    public KonserDetail detailAdmin(int idKonser) {
        return keDetail(konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new));
    }

    @Transactional(readOnly = true)
    public KonserForm formKonser(int idKonser) {
        Konser k = konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new);
        KonserForm f = new KonserForm();
        f.setNama(k.nama());
        f.setTanggal(k.tanggal());
        f.setLokasi(k.lokasi());
        return f;
    }

    @Transactional
    public int buat(KonserForm form) {
        if (!form.getTanggal().isAfter(LocalDateTime.now(clock))) {
            throw new TanggalTidakValidException();
        }
        return konserRepo.insert(new Konser(null, form.getNama().trim(), form.getTanggal(),
                form.getLokasi().trim(), StatusKonser.AKTIF));
    }

    @Transactional
    public void ubah(int idKonser, KonserForm form) {
        konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new);
        konserRepo.update(new Konser(idKonser, form.getNama().trim(), form.getTanggal(),
                form.getLokasi().trim(), null));
    }

    /** Soft delete: konser nonaktif tidak tampil bagi pelanggan, datanya tetap ada. */
    @Transactional
    public void ubahStatus(int idKonser, StatusKonser status) {
        konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new);
        konserRepo.ubahStatus(idKonser, status);
    }

    @Transactional
    public int tambahTiket(int idKonser, TiketForm form) {
        konserRepo.findById(idKonser).orElseThrow(KonserTidakDitemukanException::new);
        int idTiket;
        try {
            idTiket = tiketRepo.insert(new Tiket(null, idKonser, form.getKategori().trim(),
                    form.getHarga(), form.getKuota()));
        } catch (DuplicateKeyException e) {
            throw new KategoriDuplikatException();
        }
        kursiRepo.buatKursi(idTiket, form.getKuota());
        return idTiket;
    }

    @Transactional
    public void ubahTiket(int idKonser, int idTiket, TiketEditForm form) {
        Tiket t = tiketRepo.findById(idTiket)
                .filter(x -> x.idKonser() == idKonser)
                .orElseThrow(TiketTidakDitemukanException::new);
        try {
            tiketRepo.updateKategoriHarga(t.idTiket(), form.getKategori().trim(), form.getHarga());
        } catch (DuplicateKeyException e) {
            throw new KategoriDuplikatException();
        }
    }

    @Transactional
    public void hapusTiket(int idKonser, int idTiket) {
        Tiket t = tiketRepo.findById(idTiket)
                .filter(x -> x.idKonser() == idKonser)
                .orElseThrow(TiketTidakDitemukanException::new);
        if (tiketRepo.sudahDipesan(t.idTiket())) {
            throw new TiketSudahDipesanException();
        }
        kursiRepo.hapusByTiket(t.idTiket());
        tiketRepo.delete(t.idTiket());
    }

    // ---------- pemetaan ke tampilan ----------

    private static KonserItem keItem(KonserRingkasan r) {
        Konser k = r.konser();
        String harga = r.hargaMulai() == null ? "Belum ada tiket" : "Mulai " + Tampilan.rupiah(r.hargaMulai());
        return new KonserItem(k.idKonser(), k.nama(), Tampilan.tanggal(k.tanggal()), Tampilan.tanggalPendek(k.tanggal()), k.lokasi(),
                k.status() == StatusKonser.AKTIF, harga, r.sisa());
    }

    private KonserDetail keDetail(Konser k) {
        List<TiketItem> tiket = tiketRepo.findByKonser(k.idKonser()).stream().map(this::keTiketItem).toList();
        return new KonserDetail(k.idKonser(), k.nama(), Tampilan.tanggal(k.tanggal()), Tampilan.tanggalPendek(k.tanggal()), k.lokasi(),
                k.status() == StatusKonser.AKTIF, tiket);
    }

    private TiketItem keTiketItem(TiketStok s) {
        Tiket t = s.tiket();
        return new TiketItem(t.idTiket(), t.kategori(), Tampilan.rupiah(t.harga()), t.harga(), t.kuota(), s.sisa());
    }
}
