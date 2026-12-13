package com.konser.ticketing.laporan.service;

import com.konser.ticketing.laporan.model.BarisPenjualan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Menyusun CSV laporan. Pemisah titik koma dan BOM UTF-8 agar langsung terbaca benar di Excel berlokal Indonesia.
 * Nilai uang berupa angka rupiah utuh tanpa pemisah ribuan agar bisa dijumlahkan di spreadsheet.
 */
public final class LaporanCsv {

    static final String PEMISAH = ";";
    private static final String BOM = "﻿";

    private LaporanCsv() {
    }

    public static byte[] buat(List<BarisPenjualan> baris) {
        StringBuilder sb = new StringBuilder(BOM);
        sb.append("Konser;Kategori;Jumlah Transaksi;Jumlah Tiket;Pendapatan (Rp)\r\n");
        int pesanan = 0;
        int tiket = 0;
        BigDecimal uang = BigDecimal.ZERO;
        for (BarisPenjualan b : baris) {
            sb.append(sel(b.namaKonser())).append(PEMISAH).append(sel(b.kategori())).append(PEMISAH)
                    .append(b.jumlahPesanan()).append(PEMISAH).append(b.jumlahTiket()).append(PEMISAH)
                    .append(rupiah(b.pendapatan())).append("\r\n");
            pesanan += b.jumlahPesanan();
            tiket += b.jumlahTiket();
            uang = uang.add(b.pendapatan());
        }
        sb.append("TOTAL;;").append(pesanan).append(PEMISAH).append(tiket).append(PEMISAH).append(rupiah(uang)).append("\r\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    static String rupiah(BigDecimal nilai) {
        return nilai.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    /** Mengutip sel bila perlu, dan menetralkan awalan rumus (=, +, -, @) agar tidak dieksekusi spreadsheet. */
    static String sel(String nilai) {
        String v = nilai == null ? "" : nilai;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(PEMISAH) || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
