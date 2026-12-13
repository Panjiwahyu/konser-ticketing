package com.konser.ticketing.alur;

import com.konser.ticketing.laporan.dto.LaporanTampil;
import com.konser.ticketing.laporan.service.LaporanService;
import com.konser.ticketing.laporan.service.LaporanService.Periode;
import com.konser.ticketing.pembayaran.service.HasilCallback;
import com.konser.ticketing.pemesanan.dto.RiwayatTampil;
import com.konser.ticketing.pemesanan.service.PemesananQuery;
import com.konser.ticketing.pemesanan.service.PemesananTidakDitemukanException;
import com.konser.ticketing.pemesanan.service.RiwayatService;
import com.konser.ticketing.auth.service.EmailSudahTerdaftarException;
import com.konser.ticketing.tiket.service.ETiketService;
import com.konser.ticketing.tiket.service.ETiketTidakDitemukanException;
import com.konser.ticketing.verifikasi.service.KeputusanSudahDiambilException;
import com.konser.ticketing.verifikasi.service.KeputusanTidakValidException;
import com.konser.ticketing.verifikasi.service.VerifikasiService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uji lintas alur dari sisi pengguna: daftar, pesan, bayar, tiket, riwayat, validasi admin, dan laporan,
 * pada database sungguhan. Tiap test menelusuri satu alur utuh.
 */
class AlurPenggunaIntegrationTest extends DasarAlurTest {

    @Autowired ETiketService eTiket;
    @Autowired RiwayatService riwayat;
    @Autowired PemesananQuery query;
    @Autowired LaporanService laporan;
    @Autowired VerifikasiService verifikasi;

    Periode hariIni() {
        return new Periode(LocalDate.now(), LocalDate.now());
    }

    LaporanTampil laporanKonserUji() {
        return laporan.laporan(hariIni(), idKonser);
    }

    @Test
    void alurBeliSampaiTiketTerbitDanMasukRiwayatDanLaporan() {
        int idPesanan = pesan(pelangganA, 2);

        // sebelum bayar: kursi Pending, riwayat menunggu pembayaran, belum ada tiket
        assertEquals(2, hitungKursi("Pending"));
        assertEquals("Menunggu Pembayaran", riwayat.riwayat(pelangganA).get(0).status());
        assertTrue(kodeTiket(idPesanan).isEmpty());
        assertTrue(laporanKonserUji().kosong());

        assertEquals(HasilCallback.DIPROSES, bayar(pelangganA, idPesanan, "SUKSES", true));

        assertEquals("Sukses", statusTransaksi(idPesanan));
        assertEquals("Dibayar", statusPesanan(idPesanan));
        assertEquals(2, hitungKursi("Terjual"));
        List<String> kode = kodeTiket(idPesanan);
        assertEquals(2, kode.size());
        assertEquals(2, new HashSet<>(kode).size(), "kode tiket harus unik");

        // pemilik dapat QR dan PDF yang valid
        assertTrue(eTiket.qrSvg(pelangganA, kode.get(0)).contains("<svg"));
        byte[] pdf = eTiket.pdf(pelangganA, kode.get(0));
        assertEquals("%PDF-", new String(pdf, 0, 5, StandardCharsets.US_ASCII));

        // pelanggan lain tidak bisa mengambil tiket itu, dan pesanannya pun tidak terlihat
        assertThrows(ETiketTidakDitemukanException.class, () -> eTiket.pdf(pelangganB, kode.get(0)));
        assertThrows(ETiketTidakDitemukanException.class, () -> eTiket.qrSvg(pelangganB, kode.get(0)));
        assertThrows(PemesananTidakDitemukanException.class, () -> query.lihat(pelangganB, idPesanan));
        assertTrue(riwayat.riwayat(pelangganB).isEmpty());

        // riwayat pemilik
        RiwayatTampil baris = riwayat.riwayat(pelangganA).get(0);
        assertEquals("Dibayar", baris.status());
        assertTrue(baris.punyaTiket());
        assertEquals(2, query.lihat(pelangganA, idPesanan).tiket().size());

        // laporan: dua tiket, Rp 200.000
        LaporanTampil l = laporanKonserUji();
        assertEquals(1, l.totalPesanan());
        assertEquals(2, l.totalTiket());
        assertEquals("Rp 200.000", l.totalPendapatan());

        // callback duplikat tidak menggandakan tiket maupun laporan
        assertEquals(HasilCallback.DUPLIKAT, kirimCallback(idPesanan, "SUKSES"));
        assertEquals(2, kodeTiket(idPesanan).size());
        assertEquals("Rp 200.000", laporanKonserUji().totalPendapatan());
    }

    @Test
    void alurBayarGagalMelepasKursiTanpaTiketDanTanpaLaporan() {
        int idPesanan = pesan(pelangganA, 2);
        assertEquals(HasilCallback.DIPROSES, bayar(pelangganA, idPesanan, "GAGAL", true));

        assertEquals("Gagal", statusTransaksi(idPesanan));
        assertEquals("Dibatalkan", statusPesanan(idPesanan));
        assertEquals(0, hitungKursi("Pending"));
        assertEquals(0, hitungKursi("Terjual"));
        assertEquals(10, hitungKursi("Tersedia"));
        assertTrue(kodeTiket(idPesanan).isEmpty());
        assertTrue(laporanKonserUji().kosong());
        assertFalse(riwayat.riwayat(pelangganA).get(0).punyaTiket());

        // kursi yang dilepas bisa dipesan orang lain
        int pesananB = pesan(pelangganB, 1);
        assertEquals("Menunggu Pembayaran", statusPesanan(pesananB));
    }

    @Test
    void alurSignatureSalahLaluAdminMenyetujuiTiketTerbitDanMasukLaporan() {
        int idPesanan = pesan(pelangganA, 1);
        assertEquals(HasilCallback.PERLU_VERIFIKASI, bayar(pelangganA, idPesanan, "SUKSES", false));

        assertEquals("Perlu Verifikasi", statusTransaksi(idPesanan));
        assertEquals("Menunggu Verifikasi", riwayat.riwayat(pelangganA).get(0).status());
        assertTrue(kodeTiket(idPesanan).isEmpty());
        assertTrue(laporanKonserUji().kosong(), "transaksi belum final tidak boleh dihitung");
        assertTrue(verifikasi.antrean().stream().anyMatch(a -> a.idTransaksi() == idTransaksi(idPesanan)));

        verifikasi.setujui(idTransaksi(idPesanan), admin, "dana sudah masuk");

        assertEquals("Sukses", statusTransaksi(idPesanan));
        assertEquals("Dibayar", statusPesanan(idPesanan));
        assertEquals(1, kodeTiket(idPesanan).size());
        assertEquals("Rp 100.000", laporanKonserUji().totalPendapatan());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM log_verifikasi", Integer.class));
        assertTrue(verifikasi.antrean().stream().noneMatch(a -> a.idTransaksi() == idTransaksi(idPesanan)));

        // admin kedua tidak bisa memutuskan ulang
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.tolak(idTransaksi(idPesanan), admin, "terlambat"));
        assertEquals(1, kodeTiket(idPesanan).size());
    }

    @Test
    void alurSignatureSalahLaluAdminMenolakKursiDilepasTanpaLaporan() {
        int idPesanan = pesan(pelangganA, 2);
        bayar(pelangganA, idPesanan, "SUKSES", false);
        int idTrx = idTransaksi(idPesanan);

        assertThrows(KeputusanTidakValidException.class, () -> verifikasi.tolak(idTrx, admin, "  "),
                "catatan wajib saat menolak");
        assertEquals("Perlu Verifikasi", statusTransaksi(idPesanan));

        verifikasi.tolak(idTrx, admin, "tidak ada dana masuk");

        assertEquals("Gagal", statusTransaksi(idPesanan));
        assertEquals("Dibatalkan", statusPesanan(idPesanan));
        assertEquals(10, hitungKursi("Tersedia"));
        assertTrue(kodeTiket(idPesanan).isEmpty());
        assertTrue(laporanKonserUji().kosong());
        assertThrows(KeputusanSudahDiambilException.class, () -> verifikasi.setujui(idTrx, admin, "ralat"));
    }

    @Test
    void membatalkanPesananSebelumBayarMelepasKursi() {
        int idPesanan = pesan(pelangganA, 3);
        assertEquals(3, hitungKursi("Pending"));
        assertTrue(pemesanan.batalkan(pelangganA, idPesanan));
        assertEquals("Dibatalkan", statusPesanan(idPesanan));
        assertEquals(10, hitungKursi("Tersedia"));
        int milikA = pesan(pelangganA, 1);
        assertThrows(PemesananTidakDitemukanException.class, () -> pemesanan.batalkan(pelangganB, milikA),
                "orang lain tidak boleh membatalkan");
        assertEquals("Menunggu Pembayaran", statusPesanan(milikA));
    }

    @Test
    void pesananOrangLainTidakTerlihat() {
        int idPesanan = pesan(pelangganA, 1);
        assertThrows(PemesananTidakDitemukanException.class, () -> query.lihat(pelangganB, idPesanan));
    }

    @Test
    void registrasiEmailKembarDitolak() {
        assertThrows(EmailSudahTerdaftarException.class, () -> daftar("Orang Lain", EMAIL_A.toUpperCase()));
    }

    @Test
    void laporanPerKonserHanyaMenghitungKonserYangDipilih() {
        int idPesanan = pesan(pelangganA, 1);
        bayar(pelangganA, idPesanan, "SUKSES", true);
        int konserLain = sisip("INSERT INTO konser (nama, tanggal, lokasi, status) VALUES ('Uji Alur Lain', "
                + "DATE_ADD(NOW(), INTERVAL 40 DAY), 'Uji', 'aktif')");
        assertEquals("Rp 100.000", laporan.laporan(hariIni(), idKonser).totalPendapatan());
        assertTrue(laporan.laporan(hariIni(), konserLain).kosong());
        assertTrue(laporan.laporan(hariIni(), null).baris().stream().anyMatch(b -> b.konser().equals("Uji Alur")));
    }
}
