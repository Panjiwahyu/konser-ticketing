package com.konser.ticketing.tiket.pdf;

import com.konser.ticketing.common.util.Tampilan;
import com.konser.ticketing.tiket.model.TiketRincian;
import com.konser.ticketing.tiket.qr.QrEncoder;

import java.util.List;

/** Menyusun halaman e-ticket (A5 tegak) dari data tiket. */
public final class TiketPdf {

    private static final double W = 419.53, H = 595.28;         // A5 dalam poin
    private static final double M = 36;                         // margin

    private TiketPdf() {
    }

    public static byte[] buat(TiketRincian t) {
        PdfSederhana pdf = new PdfSederhana(W, H);
        pdf.kotak(0, H - 74, W, 74, 0.29, 0.18, 0.15);           // pita judul cokelat
        pdf.teks(PdfSederhana.FONT_TEBAL, 11, M, H - 30, "AMBYARRR  -  E-TICKET", 1);
        pdf.teks(PdfSederhana.FONT_BIASA, 9, M, H - 48, "Tunjukkan kode QR ini di pintu masuk.", 0.9);

        double y = H - 110;
        List<String> judul = PdfSederhana.bungkus(t.namaKonser().toUpperCase(), 20, W - 2 * M, 3);
        for (String baris : judul) {
            pdf.teks(PdfSederhana.FONT_TEBAL, 20, M, y, baris);
            y -= 25;
        }
        y -= 8;
        y = baris(pdf, y, "TANGGAL", Tampilan.tanggal(t.tanggalKonser()));
        y = baris(pdf, y, "LOKASI", t.lokasi());
        y = baris(pdf, y, "KATEGORI", t.kategori());
        y = baris(pdf, y, "KURSI", t.nomorKursi());
        y = baris(pdf, y, "PEMILIK", t.namaPemilik());

        boolean[][] qr = QrEncoder.encode(t.kode());
        int zona = 4;
        double sisi = 190;
        double modul = sisi / (qr.length + zona * 2);
        double x0 = (W - sisi) / 2, y0 = 92;
        pdf.kotak(x0, y0, sisi, sisi, 1, 1, 1);
        pdf.bingkai(x0, y0, sisi, sisi, 0.8);
        for (int r = 0; r < qr.length; r++) {
            for (int c = 0; c < qr.length; c++) {
                if (qr[r][c]) {
                    pdf.kotak(x0 + (c + zona) * modul, y0 + sisi - (r + zona + 1) * modul, modul + 0.02, modul + 0.02, 0, 0, 0);
                }
            }
        }
        pdf.teks(PdfSederhana.FONT_MONO, 12, M, 66, t.kode());
        pdf.teks(PdfSederhana.FONT_BIASA, 8, M, 44, "Terbit " + Tampilan.tanggal(t.diterbitkan())
                + "  |  Pesanan #" + t.idPemesanan());
        pdf.teks(PdfSederhana.FONT_BIASA, 8, M, 32, "Satu kode berlaku untuk satu kursi. Jangan bagikan kode ini kepada orang lain.");
        return pdf.bytes();
    }

    private static double baris(PdfSederhana pdf, double y, String label, String nilai) {
        pdf.teks(PdfSederhana.FONT_BIASA, 8, M, y, label);
        pdf.teks(PdfSederhana.FONT_TEBAL, 11, M + 78, y, PdfSederhana.potong(nilai, 11, W - 2 * M - 78));
        return y - 18;
    }
}
