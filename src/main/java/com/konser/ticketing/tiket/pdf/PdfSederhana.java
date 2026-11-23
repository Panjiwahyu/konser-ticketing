package com.konser.ticketing.tiket.pdf;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Penulis PDF satu halaman yang sangat sederhana (tanpa pustaka luar): teks dengan font bawaan
 * (Helvetica, Helvetica-Bold, Courier) dan persegi panjang berwarna. Cukup untuk e-ticket.
 * Koordinat dalam poin, titik asal di kiri bawah.
 */
public final class PdfSederhana {

    public static final String FONT_BIASA = "F1";
    public static final String FONT_TEBAL = "F2";
    public static final String FONT_MONO = "F3";

    private static final Charset WIN_1252 = Charset.forName("windows-1252");

    private final double lebar;
    private final double tinggi;
    private final StringBuilder isi = new StringBuilder();

    public PdfSederhana(double lebar, double tinggi) {
        this.lebar = lebar;
        this.tinggi = tinggi;
    }

    private static String n(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** Persegi panjang terisi; warna RGB 0..1. */
    public PdfSederhana kotak(double x, double y, double w, double h, double r, double g, double b) {
        isi.append(n(r)).append(' ').append(n(g)).append(' ').append(n(b)).append(" rg\n")
                .append(n(x)).append(' ').append(n(y)).append(' ').append(n(w)).append(' ').append(n(h)).append(" re f\n");
        return this;
    }

    /** Garis tepi persegi panjang. */
    public PdfSederhana bingkai(double x, double y, double w, double h, double tebal) {
        isi.append("0 0 0 RG ").append(n(tebal)).append(" w ")
                .append(n(x)).append(' ').append(n(y)).append(' ').append(n(w)).append(' ').append(n(h)).append(" re S\n");
        return this;
    }

    public PdfSederhana teks(String font, double ukuran, double x, double y, String teks) {
        return teks(font, ukuran, x, y, teks, 0);
    }

    /** Teks dengan warna abu-abu 0 (hitam) sampai 1 (putih). */
    public PdfSederhana teks(String font, double ukuran, double x, double y, String teks, double abu) {
        isi.append(n(abu)).append(" g BT /").append(font).append(' ').append(n(ukuran)).append(" Tf ")
                .append(n(x)).append(' ').append(n(y)).append(" Td (").append(escape(teks)).append(") Tj ET\n");
        return this;
    }

    /** Memotong teks agar tidak melebihi lebar kira-kira (rata-rata 0,55 em), diakhiri "..." bila dipotong. */
    public static String potong(String teks, double ukuran, double lebarMaks) {
        int maks = Math.max(4, (int) (lebarMaks / (ukuran * 0.55)));
        if (teks.length() <= maks) {
            return teks;
        }
        return teks.substring(0, maks - 3) + "...";
    }

    /** Memecah teks menjadi beberapa baris berdasarkan kata. */
    public static List<String> bungkus(String teks, double ukuran, double lebarMaks, int maksBaris) {
        int maks = Math.max(4, (int) (lebarMaks / (ukuran * 0.55)));
        List<String> baris = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String kata : teks.split("\\s+")) {
            while (kata.length() > maks) {                      // kata sangat panjang dipotong paksa
                if (cur.length() > 0) {
                    baris.add(cur.toString());
                    cur.setLength(0);
                }
                baris.add(kata.substring(0, maks));
                kata = kata.substring(maks);
            }
            if (cur.length() > 0 && cur.length() + 1 + kata.length() > maks) {
                baris.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) {
                cur.append(' ');
            }
            cur.append(kata);
        }
        if (cur.length() > 0) {
            baris.add(cur.toString());
        }
        if (baris.size() > maksBaris) {
            List<String> pendek = new ArrayList<>(baris.subList(0, maksBaris));
            pendek.set(maksBaris - 1, potong(pendek.get(maksBaris - 1) + "...", ukuran, lebarMaks));
            return pendek;
        }
        return baris;
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(WIN_1252)) {
            int c = b & 0xFF;
            if (c == '(' || c == ')' || c == '\\') {
                sb.append('\\').append((char) c);
            } else if (c >= 32 && c < 127) {
                sb.append((char) c);
            } else if (c == '\n' || c == '\r') {
                sb.append(' ');
            } else {
                sb.append(String.format("\\%03o", c));
            }
        }
        return sb.toString();
    }

    public byte[] bytes() {
        byte[] stream = isi.toString().getBytes(StandardCharsets.ISO_8859_1);
        List<byte[]> objek = new ArrayList<>();
        objek.add(s("<< /Type /Catalog /Pages 2 0 R >>"));
        objek.add(s("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"));
        objek.add(s("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + n(lebar) + " " + n(tinggi) + "] "
                + "/Resources << /Font << /F1 4 0 R /F2 5 0 R /F3 6 0 R >> >> /Contents 7 0 R >>"));
        objek.add(s("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objek.add(s("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        objek.add(s("<< /Type /Font /Subtype /Type1 /BaseFont /Courier-Bold /Encoding /WinAnsiEncoding >>"));
        ByteArrayOutputStream konten = new ByteArrayOutputStream();
        konten.writeBytes(s("<< /Length " + stream.length + " >>\nstream\n"));
        konten.writeBytes(stream);
        konten.writeBytes(s("\nendstream"));
        objek.add(konten.toByteArray());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(s("%PDF-1.4\n%âãÏÓ\n"));
        int[] offset = new int[objek.size()];
        for (int i = 0; i < objek.size(); i++) {
            offset[i] = out.size();
            out.writeBytes(s((i + 1) + " 0 obj\n"));
            out.writeBytes(objek.get(i));
            out.writeBytes(s("\nendobj\n"));
        }
        int xref = out.size();
        StringBuilder x = new StringBuilder("xref\n0 " + (objek.size() + 1) + "\n0000000000 65535 f \n");
        for (int o : offset) {
            x.append(String.format(Locale.ROOT, "%010d 00000 n \n", o));
        }
        x.append("trailer\n<< /Size ").append(objek.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF\n");
        out.writeBytes(s(x.toString()));
        return out.toByteArray();
    }

    private static byte[] s(String t) {
        return t.getBytes(StandardCharsets.ISO_8859_1);
    }
}
