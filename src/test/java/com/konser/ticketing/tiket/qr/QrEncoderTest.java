package com.konser.ticketing.tiket.qr;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class QrEncoderTest {

    /** Hash matriks yang sudah dibuktikan terbaca oleh pembaca QR (OpenCV) untuk kode tiket contoh. */
    private static String hash(boolean[][] m) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (boolean[] baris : m) {
            for (boolean c : baris) sb.append(c ? '1' : '0');
            sb.append('\n');
        }
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void kodeTiketContohMenghasilkanMatriksYangSudahTerbukti() throws Exception {
        boolean[][] m = QrEncoder.encode("TKT-A1B2C3D4E5F60718");
        assertEquals(25, m.length);                               // versi 2
        assertEquals("1d9eb6550a0908f699abdde7d5a8851ab9319e8fa5a15a8f8df3e112ed45a667", hash(m));
    }

    @Test
    void teksSatuHurufMenghasilkanVersiSatu() throws Exception {
        boolean[][] m = QrEncoder.encode("A");
        assertEquals(21, m.length);
        assertEquals("a3196dc801b55f45c46ca02b41e3fd1b15b259c324ac3b6b4dfab5b3fe4937ef", hash(m));
    }

    @Test
    void ukuranMengikutiVersiDanMatriksPersegi() {
        int[] panjang = {1, 14, 15, 26, 42, 78, 106, 150, 213};
        int terakhir = 0;
        for (int p : panjang) {
            boolean[][] m = QrEncoder.encode("x".repeat(p));
            assertEquals(m.length, m[0].length);
            assertEquals(1, (m.length - 17) % 4 == 0 ? 1 : 0);
            assertTrue(m.length >= terakhir, "ukuran tidak boleh mengecil saat teks memanjang");
            terakhir = m.length;
        }
        assertEquals(57, terakhir);                               // versi 10
    }

    @Test
    void polaPencariAdaDiTigaSudutDanTimingBergantian() {
        boolean[][] m = QrEncoder.encode("TKT-ABC");
        int n = m.length;
        int[][] pusat = {{3, 3}, {n - 4, 3}, {3, n - 4}};
        for (int[] c : pusat) {
            assertTrue(m[c[1]][c[0]]);                            // inti gelap
            assertFalse(m[c[1]][c[0] + 2]);                       // cincin terang
            assertTrue(m[c[1]][c[0] + 3]);                        // cincin luar gelap
        }
        for (int i = 8; i < n - 8; i++) {
            assertEquals(i % 2 == 0, m[6][i]);
            assertEquals(i % 2 == 0, m[i][6]);
        }
        assertTrue(m[n - 8][8]);                                  // modul gelap tetap
    }

    @Test
    void hasilSamaUntukMasukanSama() {
        boolean[][] a = QrEncoder.encode("TKT-0123456789ABCDEF");
        boolean[][] b = QrEncoder.encode("TKT-0123456789ABCDEF");
        for (int y = 0; y < a.length; y++) {
            for (int x = 0; x < a.length; x++) {
                assertEquals(a[y][x], b[y][x]);
            }
        }
    }

    @Test
    void teksTerlaluPanjangDitolak() {
        assertThrows(IllegalArgumentException.class, () -> QrEncoder.encode("x".repeat(214)));
    }

    @Test
    void svgBerisiPathDanZonaTenang() {
        String svg = QrSvg.svg(QrEncoder.encode("A"), 4);
        assertTrue(svg.startsWith("<svg"));
        assertTrue(svg.contains("viewBox=\"0 0 29 29\""));       // 21 + 2 x 4
        assertTrue(svg.contains("<path"));
        assertTrue(svg.endsWith("</svg>"));
    }
}
