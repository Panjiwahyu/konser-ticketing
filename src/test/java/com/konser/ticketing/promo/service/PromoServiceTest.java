package com.konser.ticketing.promo.service;

import com.konser.ticketing.promo.dto.HasilPromo;
import com.konser.ticketing.promo.dto.PromoBaris;
import com.konser.ticketing.promo.dto.PromoForm;
import com.konser.ticketing.promo.model.TipeDiskon;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PromoServiceTest {

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    private static final LocalDate HARI_INI = LocalDate.of(2026, 11, 22);

    private FakePromoRepo repo;
    private PromoService service;

    @BeforeEach
    void siapkan() {
        repo = new FakePromoRepo();
        Clock tetap = Clock.fixed(HARI_INI.atTime(10, 0).atZone(WIB).toInstant(), WIB);
        service = new PromoService(repo, tetap);
    }

    private PromoForm form(String kode, TipeDiskon tipe, String nilai, LocalDate mulai, LocalDate sampai, Integer kuota) {
        PromoForm f = new PromoForm();
        f.setKode(kode);
        f.setTipe(tipe);
        f.setNilai(new BigDecimal(nilai));
        f.setBerlakuMulai(mulai);
        f.setBerlakuSampai(sampai);
        f.setKuota(kuota);
        return f;
    }

    private int buatAktif(String kode, TipeDiskon tipe, String nilai, Integer kuota) {
        return service.buat(form(kode, tipe, nilai, HARI_INI.minusDays(5), HARI_INI.plusDays(5), kuota));
    }

    @Test
    void kodeDisimpanHurufBesarTanpaSpasi() {
        int id = service.buat(form("  hemat50 ", TipeDiskon.NOMINAL, "50000", HARI_INI, HARI_INI, null));
        assertEquals("HEMAT50", repo.data.get(id).kode());
    }

    @Test
    void kodeDuplikatDitolakTanpaMelihatHurufBesarKecil() {
        buatAktif("HEMAT50", TipeDiskon.NOMINAL, "50000", null);
        assertThrows(KodePromoDuplikatException.class,
                () -> buatAktif("hemat50", TipeDiskon.NOMINAL, "10000", null));
        assertEquals(1, repo.data.size());
    }

    @Test
    void ubahPromoDenganKodeMilikSendiriBolehTapiKodeMilikLainDitolak() {
        int a = buatAktif("AAA", TipeDiskon.PERSEN, "10", null);
        buatAktif("BBB", TipeDiskon.PERSEN, "10", null);
        service.ubah(a, form("AAA", TipeDiskon.PERSEN, "20", HARI_INI, HARI_INI, null));
        assertEquals(0, new BigDecimal("20").compareTo(repo.data.get(a).nilai()));
        assertThrows(KodePromoDuplikatException.class,
                () -> service.ubah(a, form("BBB", TipeDiskon.PERSEN, "20", HARI_INI, HARI_INI, null)));
    }

    @Test
    void tanggalBerakhirSebelumMulaiDitolak() {
        PromoTidakValidException e = assertThrows(PromoTidakValidException.class,
                () -> service.buat(form("X", TipeDiskon.PERSEN, "10", HARI_INI, HARI_INI.minusDays(1), null)));
        assertEquals("berlakuSampai", e.getField());
    }

    @Test
    void persenLebihDariSeratusDitolakNominalBoleh() {
        PromoTidakValidException e = assertThrows(PromoTidakValidException.class,
                () -> service.buat(form("X", TipeDiskon.PERSEN, "101", HARI_INI, HARI_INI, null)));
        assertEquals("nilai", e.getField());
        assertDoesNotThrow(() -> service.buat(form("Y", TipeDiskon.NOMINAL, "101", HARI_INI, HARI_INI, null)));
    }

    @Test
    void ubahPromoTakAdaMelempar404() {
        assertThrows(PromoTidakDitemukanException.class,
                () -> service.ubah(99, form("X", TipeDiskon.PERSEN, "10", HARI_INI, HARI_INI, null)));
    }

    @Test
    void cekPromoBerlakuMenghitungPotongan() {
        buatAktif("DISKON10", TipeDiskon.PERSEN, "10", null);
        HasilPromo h = service.cekPromo(" diskon10 ", new BigDecimal("1000000"));
        assertTrue(h.valid());
        assertEquals(0, new BigDecimal("100000").compareTo(h.potongan()));
    }

    @Test
    void cekPromoTanpaKodeTidakAdaPesan() {
        HasilPromo h = service.cekPromo("  ", new BigDecimal("1000"));
        assertFalse(h.valid());
        assertNull(h.pesan());
        assertEquals(0, h.potongan().signum());
    }

    @Test
    void cekPromoKodeSalahDitolakDenganPesan() {
        HasilPromo h = service.cekPromo("NGAWUR", new BigDecimal("1000"));
        assertFalse(h.valid());
        assertEquals("Kode promo tidak ditemukan.", h.pesan());
    }

    @Test
    void cekPromoKedaluwarsaDanBelumBerlaku() {
        service.buat(form("LAMA", TipeDiskon.PERSEN, "10", HARI_INI.minusDays(10), HARI_INI.minusDays(1), null));
        service.buat(form("NANTI", TipeDiskon.PERSEN, "10", HARI_INI.plusDays(1), HARI_INI.plusDays(9), null));
        HasilPromo lama = service.cekPromo("LAMA", new BigDecimal("1000"));
        HasilPromo nanti = service.cekPromo("NANTI", new BigDecimal("1000"));
        assertFalse(lama.valid());
        assertTrue(lama.pesan().contains("kedaluwarsa"));
        assertFalse(nanti.valid());
        assertTrue(nanti.pesan().contains("belum berlaku"));
        assertEquals(0, lama.potongan().signum());
    }

    @Test
    void cekPromoHariTerakhirMasihBerlaku() {
        service.buat(form("HARIINI", TipeDiskon.PERSEN, "10", HARI_INI.minusDays(3), HARI_INI, null));
        assertTrue(service.cekPromo("HARIINI", new BigDecimal("1000")).valid());
    }

    @Test
    void cekPromoKuotaHabisDitolak() {
        buatAktif("HABIS", TipeDiskon.PERSEN, "10", 1);
        int id = repo.findByKode("HABIS").get().idPromo();
        assertTrue(service.pakaiKuota(id));
        HasilPromo h = service.cekPromo("HABIS", new BigDecimal("1000"));
        assertFalse(h.valid());
        assertTrue(h.pesan().contains("habis"));
    }

    @Test
    void pakaiKuotaTepatSebanyakKuota() {
        buatAktif("TIGA", TipeDiskon.PERSEN, "10", 3);
        int id = repo.findByKode("TIGA").get().idPromo();
        int berhasil = 0;
        for (int i = 0; i < 10; i++) {
            if (service.pakaiKuota(id)) berhasil++;
        }
        assertEquals(3, berhasil);
        assertEquals(0, repo.data.get(id).kuota().intValue());
    }

    @Test
    void promoTanpaBatasSelaluBisaDipakai() {
        buatAktif("BEBAS", TipeDiskon.PERSEN, "10", null);
        int id = repo.findByKode("BEBAS").get().idPromo();
        for (int i = 0; i < 5; i++) assertTrue(service.pakaiKuota(id));
    }

    @Test
    void potonganTidakMelebihiSubtotalDiCheckout() {
        buatAktif("BESAR", TipeDiskon.NOMINAL, "500000", null);
        HasilPromo h = service.cekPromo("BESAR", new BigDecimal("150000"));
        assertEquals(0, new BigDecimal("150000").compareTo(h.potongan()));
    }

    @Test
    void daftarMenampilkanStatus() {
        buatAktif("AKTIF1", TipeDiskon.PERSEN, "10", null);
        service.buat(form("LAMA", TipeDiskon.NOMINAL, "5000", HARI_INI.minusDays(10), HARI_INI.minusDays(1), 5));
        List<PromoBaris> baris = service.daftar();
        assertEquals(2, baris.size());
        PromoBaris aktif = baris.stream().filter(b -> b.kode().equals("AKTIF1")).findFirst().get();
        PromoBaris lama = baris.stream().filter(b -> b.kode().equals("LAMA")).findFirst().get();
        assertEquals("Aktif", aktif.status());
        assertEquals("10%", aktif.diskon());
        assertEquals("Tanpa batas", aktif.kuota());
        assertEquals("Kedaluwarsa", lama.status());
        assertEquals("Rp 5.000", lama.diskon());
    }
}
