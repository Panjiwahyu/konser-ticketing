package com.konser.ticketing.tiket.pdf;

import com.konser.ticketing.tiket.model.TiketRincian;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class TiketPdfTest {

    static TiketRincian contoh(String konser) {
        return new TiketRincian("TKT-A1B2C3D4E5F60718", "B-07", "VIP", konser,
                LocalDateTime.of(2026, 12, 5, 19, 0), "Balai Sarbini, Jakarta", 1, "Budi (Ö) \\ )",
                42, LocalDateTime.of(2026, 11, 23, 5, 0));
    }

    @Test
    void berkasPdfValidDenganTabelXrefYangBenar() {
        byte[] pdf = TiketPdf.buat(contoh("Senja di Kaset"));
        String s = new String(pdf, StandardCharsets.ISO_8859_1);
        assertTrue(s.startsWith("%PDF-1.4"));
        assertTrue(s.trim().endsWith("%%EOF"));

        Matcher mulai = Pattern.compile("startxref\\n(\\d+)\\n%%EOF").matcher(s);
        assertTrue(mulai.find());
        int posisiXref = Integer.parseInt(mulai.group(1));
        assertTrue(s.startsWith("xref", posisiXref));

        Matcher entri = Pattern.compile("(\\d{10}) 00000 n ").matcher(s.substring(posisiXref));
        int nomor = 0;
        while (entri.find()) {
            nomor++;
            int offset = Integer.parseInt(entri.group(1));
            assertTrue(s.startsWith(nomor + " 0 obj", offset), "offset objek " + nomor + " salah");
        }
        assertEquals(7, nomor);
    }

    @Test
    void berisiKodeDanDataTiketSertaKarakterKhususDiloloskan() {
        String s = new String(TiketPdf.buat(contoh("Senja di Kaset")), StandardCharsets.ISO_8859_1);
        assertTrue(s.contains("(TKT-A1B2C3D4E5F60718) Tj"));
        assertTrue(s.contains("(SENJA DI KASET) Tj"));
        assertTrue(s.contains("(Budi \\(\\326\\) \\\\ \\)) Tj"));   // ( ) \ dan Ö diloloskan
    }

    @Test
    void namaKonserPanjangDibungkusMaksimalTigaBaris() {
        String panjang = "NAMA KONSER YANG SANGAT PANJANG ".repeat(12);
        List<String> baris = PdfSederhana.bungkus(panjang, 20, 347, 3);
        assertEquals(3, baris.size());
        assertTrue(baris.get(2).endsWith("..."));
        String s = new String(TiketPdf.buat(contoh(panjang)), StandardCharsets.ISO_8859_1);
        assertTrue(s.startsWith("%PDF"));
    }

    @Test
    void potongMemendekkanTeksPanjang() {
        assertEquals("abc", PdfSederhana.potong("abc", 11, 300));
        String p = PdfSederhana.potong("x".repeat(100), 11, 100);
        assertTrue(p.endsWith("...") && p.length() < 100);
    }
}
