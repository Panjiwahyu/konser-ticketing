package com.konser.ticketing.laporan.service;

import com.konser.ticketing.laporan.model.BarisPenjualan;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LaporanCsvTest {

    static BarisPenjualan b(String konser, String kategori, int pesanan, int tiket, String uang) {
        return new BarisPenjualan(1, konser, kategori, pesanan, tiket, new BigDecimal(uang));
    }

    static String isi(List<BarisPenjualan> baris) {
        return new String(LaporanCsv.buat(baris), StandardCharsets.UTF_8);
    }

    @Test
    void berisiBomJudulKolomBarisDanTotal() {
        String s = isi(List.of(b("Senja", "VIP", 2, 3, "1500000.00"), b("Senja", "Reguler", 1, 1, "250000.00")));
        assertTrue(s.startsWith("﻿Konser;Kategori;Jumlah Transaksi;Jumlah Tiket;Pendapatan (Rp)\r\n"));
        assertTrue(s.contains("Senja;VIP;2;3;1500000\r\n"));
        assertTrue(s.contains("Senja;Reguler;1;1;250000\r\n"));
        assertTrue(s.endsWith("TOTAL;;3;4;1750000\r\n"));
    }

    @Test
    void periodeKosongHanyaBarisTotalNol() {
        String s = isi(List.of());
        assertTrue(s.endsWith("TOTAL;;0;0;0\r\n"));
        assertEquals(2, s.split("\r\n").length);
    }

    @Test
    void sel_dikutipBilaMengandungPemisahKutipAtauBarisBaru() {
        assertEquals("\"A;B\"", LaporanCsv.sel("A;B"));
        assertEquals("\"Konser \"\"Spesial\"\"\"", LaporanCsv.sel("Konser \"Spesial\""));
        assertEquals("\"a\nb\"", LaporanCsv.sel("a\nb"));
        assertEquals("Biasa", LaporanCsv.sel("Biasa"));
        assertEquals("", LaporanCsv.sel(null));
    }

    @Test
    void awalanRumusDinetralkan() {
        assertEquals("'=1+1", LaporanCsv.sel("=1+1"));
        assertEquals("'+62", LaporanCsv.sel("+62"));
        assertEquals("'-5", LaporanCsv.sel("-5"));
        assertEquals("'@SUM(A1)", LaporanCsv.sel("@SUM(A1)"));
        assertEquals("a=b", LaporanCsv.sel("a=b"));
    }

    @Test
    void rupiahDibulatkanTanpaNotasiIlmiahAtauPemisahRibuan() {
        assertEquals("1500000", LaporanCsv.rupiah(new BigDecimal("1500000.00")));
        assertEquals("1000000000", LaporanCsv.rupiah(new BigDecimal("1E+9")));
        assertEquals("1001", LaporanCsv.rupiah(new BigDecimal("1000.5")));
    }
}
