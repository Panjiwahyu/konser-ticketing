package com.konser.ticketing.alur;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;

/**
 * Akses halaman per peran lewat MockMvc: anonim diarahkan ke login, pelanggan dilarang ke halaman admin,
 * tiket hanya untuk pemilik. Memakai filter keamanan sungguhan dan template sungguhan.
 */
class KeamananWebIntegrationTest extends DasarAlurTest {

    private MockHttpServletResponse ambil(String url, String email) throws Exception {
        var req = get(url);
        if (email != null) {
            req = req.session(sesi(email));
        }
        return mvc.perform(req).andReturn().getResponse();
    }

    @Test
    void anonimDiarahkanKeLoginUntukHalamanTerlindung() throws Exception {
        for (String url : List.of("/pesanan", "/admin", "/admin/laporan", "/admin/verifikasi", "/tiket/TKT-X/pdf", "/ui-kit")) {
            mvc.perform(get(url)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void halamanPublikBisaDibukaTanpaLogin() throws Exception {
        for (String url : List.of("/", "/konser", "/konser/" + idKonser, "/login", "/register")) {
            assertEquals(200, ambil(url, null).getStatus(), url);
        }
    }

    @Test
    void pelangganDilarangKeSemuaHalamanAdmin() throws Exception {
        for (String url : List.of("/admin", "/admin/konser", "/admin/promo", "/admin/laporan", "/admin/laporan.csv",
                "/admin/verifikasi")) {
            assertEquals(403, ambil(url, EMAIL_A).getStatus(), url);
        }
    }

    @Test
    void adminBisaMembukaDasborLaporanDanValidasi() throws Exception {
        for (String url : List.of("/admin", "/admin/konser", "/admin/promo", "/admin/laporan", "/admin/verifikasi")) {
            assertEquals(200, ambil(url, EMAIL_ADMIN).getStatus(), url);
        }
    }

    @Test
    void laporanMenolakTanggalMulaiSetelahTanggalAkhir() throws Exception {
        MockHttpServletResponse r = ambil("/admin/laporan?mulai=2026-12-10&akhir=2026-12-01", EMAIL_ADMIN);
        assertEquals(200, r.getStatus());
        assertTrue(r.getContentAsString().contains("Tanggal mulai tidak boleh setelah tanggal akhir."));
        assertEquals(400, ambil("/admin/laporan.csv?mulai=2026-12-10&akhir=2026-12-01", EMAIL_ADMIN).getStatus());
    }

    @Test
    void laporanCsvBisaDiunduhAdmin() throws Exception {
        int idPesanan = pesan(pelangganA, 2);
        bayar(pelangganA, idPesanan, "SUKSES", true);
        MockHttpServletResponse r = ambil("/admin/laporan.csv?konser=" + idKonser, EMAIL_ADMIN);
        assertEquals(200, r.getStatus());
        assertTrue(r.getContentType().startsWith("text/csv"));
        assertTrue(r.getHeader("Content-Disposition").contains("laporan-penjualan-"));
        String isi = r.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(isi.contains("Uji Alur;VIP;1;2;200000"), isi);
    }

    @Test
    void tiketHanyaBisaDiunduhPemilik() throws Exception {
        int idPesanan = pesan(pelangganA, 1);
        bayar(pelangganA, idPesanan, "SUKSES", true);
        String kode = kodeTiket(idPesanan).get(0);

        MockHttpServletResponse pemilik = ambil("/tiket/" + kode + "/pdf", EMAIL_A);
        assertEquals(200, pemilik.getStatus());
        assertTrue(pemilik.getContentType().startsWith("application/pdf"));
        assertEquals("%PDF-", new String(pemilik.getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII));
        assertEquals(200, ambil("/tiket/" + kode + "/qr.svg", EMAIL_A).getStatus());

        assertEquals(404, ambil("/tiket/" + kode + "/pdf", EMAIL_B).getStatus());
        assertEquals(404, ambil("/tiket/" + kode + "/qr.svg", EMAIL_B).getStatus());
        assertEquals(404, ambil("/tiket/TKT-TIDAK-ADA/pdf", EMAIL_A).getStatus());
    }

    @Test
    void halamanPesananHanyaUntukPemilikDanTemplateTampil() throws Exception {
        int idPesanan = pesan(pelangganA, 1);
        MockHttpServletResponse pemilik = ambil("/pesanan/" + idPesanan, EMAIL_A);
        assertEquals(200, pemilik.getStatus());
        assertTrue(pemilik.getContentAsString().contains("PESANAN #" + idPesanan)
                || pemilik.getContentAsString().contains("Pesanan #" + idPesanan));
        assertEquals(404, ambil("/pesanan/" + idPesanan, EMAIL_B).getStatus());
        assertEquals(200, ambil("/pesanan", EMAIL_A).getStatus());
    }

    @Test
    void halamanSetelahBayarMenampilkanETicket() throws Exception {
        int idPesanan = pesan(pelangganA, 1);
        bayar(pelangganA, idPesanan, "SUKSES", true);
        MockHttpServletResponse r = ambil("/pesanan/" + idPesanan, EMAIL_A);
        assertEquals(200, r.getStatus());
        String html = r.getContentAsString();
        assertTrue(html.contains(kodeTiket(idPesanan).get(0)));
        assertTrue(html.contains("Unduh PDF"));
    }
}
