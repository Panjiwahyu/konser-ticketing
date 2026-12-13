package com.konser.ticketing.laporan.service;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.laporan.dto.DasborTampil;
import com.konser.ticketing.laporan.dto.LaporanTampil;
import com.konser.ticketing.laporan.model.BarisPenjualan;
import com.konser.ticketing.laporan.model.KonserPilihan;
import com.konser.ticketing.laporan.repository.LaporanRepository;
import com.konser.ticketing.pembayaran.model.StatusTransaksi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LaporanService {

    static final int JUMLAH_KONSER_TERATAS = 5;
    private static final LocalDateTime AWAL = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime AKHIR = LocalDateTime.of(2100, 1, 1, 0, 0);
    private static final DateTimeFormatter BULAN = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id-ID"));
    private static final DateTimeFormatter HARI = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id-ID"));

    /** Periode laporan, kedua ujungnya termasuk. */
    public record Periode(LocalDate mulai, LocalDate akhir) {
    }

    private final LaporanRepository repo;
    private final Clock clock;

    public LaporanService(LaporanRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    /** Periode awal halaman laporan: dari tanggal 1 bulan ini sampai hari ini. */
    public Periode periodeAwal() {
        LocalDate hariIni = LocalDate.now(clock);
        return new Periode(hariIni.withDayOfMonth(1), hariIni);
    }

    /**
     * Membaca isian tanggal (yyyy-MM-dd). Isian kosong memakai nilai awal. Aturan: format harus benar dan
     * tanggal mulai tidak boleh setelah tanggal akhir (sama hari diperbolehkan).
     */
    public Periode periode(String mulai, String akhir) {
        Periode awal = periodeAwal();
        LocalDate m = baca(mulai, "mulai", awal.mulai());
        LocalDate a = baca(akhir, "akhir", awal.akhir());
        if (m.isAfter(a)) {
            throw new PeriodeTidakValidException("Tanggal mulai tidak boleh setelah tanggal akhir.");
        }
        return new Periode(m, a);
    }

    public List<KonserPilihan> daftarKonser() {
        return repo.daftarKonser();
    }

    /** Laporan tanpa mencatat apa pun (dipakai tes dan tampilan awal). */
    public LaporanTampil laporan(Periode p, Integer idKonser) {
        return susun(p, idKonser, ambil(p, idKonser));
    }

    /** Laporan yang dibuat admin: ditampilkan sekaligus dicatat pada tabel laporan. */
    @Transactional
    public LaporanTampil buatLaporan(int idAdmin, Periode p, Integer idKonser) {
        List<BarisPenjualan> baris = ambil(p, idKonser);
        repo.catatLaporan(idAdmin, LocalDate.now(clock), p.mulai(), p.akhir(), jumlah(baris));
        return susun(p, idKonser, baris);
    }

    /** Isi file CSV untuk periode dan konser yang sama dengan tampilan. */
    public byte[] csv(Periode p, Integer idKonser) {
        return LaporanCsv.buat(ambil(p, idKonser));
    }

    public String namaFileCsv(Periode p) {
        return "laporan-penjualan-" + p.mulai() + "_" + p.akhir() + ".csv";
    }

    public DasborTampil dasbor() {
        LocalDate hariIni = LocalDate.now(clock);
        LocalDateTime awalBulan = hariIni.withDayOfMonth(1).atStartOfDay();
        List<BarisPenjualan> bulanIni = repo.penjualan(awalBulan, hariIni.plusDays(1).atStartOfDay(), null);
        List<BarisPenjualan> semua = repo.penjualan(AWAL, AKHIR, null);
        return new DasborTampil(BULAN.format(hariIni),
                Tampilan.rupiah(jumlah(bulanIni)), bulanIni.stream().mapToInt(BarisPenjualan::jumlahTiket).sum(),
                bulanIni.stream().mapToInt(BarisPenjualan::jumlahPesanan).sum(),
                Tampilan.rupiah(jumlah(semua)), semua.stream().mapToInt(BarisPenjualan::jumlahTiket).sum(),
                semua.stream().mapToInt(BarisPenjualan::jumlahPesanan).sum(),
                repo.jumlahTransaksi(StatusTransaksi.PERLU_VERIFIKASI), repo.jumlahTransaksi(StatusTransaksi.PENDING),
                konserTeratas(semua));
    }

    private List<BarisPenjualan> ambil(Periode p, Integer idKonser) {
        return repo.penjualan(p.mulai().atStartOfDay(), p.akhir().plusDays(1).atStartOfDay(), idKonser);
    }

    private LaporanTampil susun(Periode p, Integer idKonser, List<BarisPenjualan> baris) {
        return new LaporanTampil(HARI.format(p.mulai()), HARI.format(p.akhir()), labelKonser(idKonser),
                baris.stream().map(b -> new LaporanTampil.Baris(b.namaKonser(), b.kategori(), b.jumlahPesanan(),
                        b.jumlahTiket(), Tampilan.rupiah(b.pendapatan()))).toList(),
                baris.stream().mapToInt(BarisPenjualan::jumlahPesanan).sum(),
                baris.stream().mapToInt(BarisPenjualan::jumlahTiket).sum(),
                Tampilan.rupiah(jumlah(baris)));
    }

    private String labelKonser(Integer idKonser) {
        if (idKonser == null) {
            return "Semua konser";
        }
        return repo.daftarKonser().stream().filter(k -> k.id() == idKonser).map(KonserPilihan::nama)
                .findFirst().orElse("Konser tidak dikenal");
    }

    private static List<DasborTampil.KonserTeratas> konserTeratas(List<BarisPenjualan> baris) {
        Map<Integer, BigDecimal> uang = new LinkedHashMap<>();
        Map<Integer, Integer> tiket = new LinkedHashMap<>();
        Map<Integer, String> nama = new LinkedHashMap<>();
        for (BarisPenjualan b : baris) {
            uang.merge(b.idKonser(), b.pendapatan(), BigDecimal::add);
            tiket.merge(b.idKonser(), b.jumlahTiket(), Integer::sum);
            nama.putIfAbsent(b.idKonser(), b.namaKonser());
        }
        List<Integer> urut = new ArrayList<>(uang.keySet());
        urut.sort((x, y) -> uang.get(y).compareTo(uang.get(x)));
        return urut.stream().limit(JUMLAH_KONSER_TERATAS)
                .map(id -> new DasborTampil.KonserTeratas(nama.get(id), tiket.get(id), Tampilan.rupiah(uang.get(id))))
                .toList();
    }

    private static BigDecimal jumlah(List<BarisPenjualan> baris) {
        return baris.stream().map(BarisPenjualan::pendapatan).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static LocalDate baca(String nilai, String nama, LocalDate bawaan) {
        if (nilai == null || nilai.isBlank()) {
            return bawaan;
        }
        try {
            return LocalDate.parse(nilai.strip());
        } catch (DateTimeParseException e) {
            throw new PeriodeTidakValidException("Format tanggal " + nama + " tidak valid.");
        }
    }
}
