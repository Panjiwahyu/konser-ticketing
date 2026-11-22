package com.konser.ticketing.promo.service;

import com.konser.ticketing.promo.model.Promo;
import com.konser.ticketing.promo.model.TipeDiskon;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PromoTest {

    private static final LocalDate MULAI = LocalDate.of(2026, 11, 1);
    private static final LocalDate SAMPAI = LocalDate.of(2026, 11, 30);

    private static Promo promo(TipeDiskon tipe, String nilai, Integer kuota) {
        return new Promo(1, "P", tipe, new BigDecimal(nilai), MULAI, SAMPAI, kuota);
    }

    private static BigDecimal rp(String v) { return new BigDecimal(v); }

    @Test
    void persenSepuluhDariSatuJuta() {
        assertEquals(0, rp("100000").compareTo(promo(TipeDiskon.PERSEN, "10", null).hitungDiskon(rp("1000000"))));
    }

    @Test
    void persenDibulatkanDuaDesimal() {
        // 15% dari 333 = 49,95
        assertEquals(rp("49.95"), promo(TipeDiskon.PERSEN, "15", null).hitungDiskon(rp("333")));
    }

    @Test
    void persenSeratusSamaDenganSubtotal() {
        assertEquals(rp("250000.00"), promo(TipeDiskon.PERSEN, "100", null).hitungDiskon(rp("250000")));
    }

    @Test
    void nominalLebihBesarDariSubtotalDipotongSebesarSubtotal() {
        assertEquals(rp("150000.00"), promo(TipeDiskon.NOMINAL, "200000", null).hitungDiskon(rp("150000")));
    }

    @Test
    void nominalSamaDenganSubtotalMenjadiGratis() {
        assertEquals(rp("50000.00"), promo(TipeDiskon.NOMINAL, "50000", null).hitungDiskon(rp("50000")));
    }

    @Test
    void nominalKurangDariSubtotal() {
        assertEquals(rp("50000.00"), promo(TipeDiskon.NOMINAL, "50000", null).hitungDiskon(rp("150000")));
    }

    @Test
    void subtotalNolAtauNegatifTidakAdaPotongan() {
        Promo p = promo(TipeDiskon.NOMINAL, "50000", null);
        assertEquals(0, p.hitungDiskon(BigDecimal.ZERO).signum());
        assertEquals(0, p.hitungDiskon(rp("-1")).signum());
    }

    @Test
    void potonganTidakPernahMelebihiSubtotal() {
        BigDecimal[] subtotal = {rp("1"), rp("99"), rp("1000"), rp("123456.78")};
        for (TipeDiskon t : TipeDiskon.values()) {
            for (BigDecimal s : subtotal) {
                BigDecimal d = promo(t, t == TipeDiskon.PERSEN ? "100" : "999999", null).hitungDiskon(s);
                assertTrue(d.compareTo(s) <= 0, t + " " + s);
                assertTrue(d.signum() >= 0);
            }
        }
    }

    @Test
    void masaBerlakuInklusif() {
        Promo p = promo(TipeDiskon.PERSEN, "10", null);
        assertTrue(p.berlakuPada(MULAI));
        assertTrue(p.berlakuPada(SAMPAI));
        assertFalse(p.berlakuPada(MULAI.minusDays(1)));
        assertFalse(p.berlakuPada(SAMPAI.plusDays(1)));
        assertTrue(p.belumBerlaku(MULAI.minusDays(1)));
        assertTrue(p.sudahKedaluwarsa(SAMPAI.plusDays(1)));
    }

    @Test
    void kuotaNolHabisKuotaNullTanpaBatas() {
        assertFalse(promo(TipeDiskon.PERSEN, "10", 0).masihAdaKuota());
        assertTrue(promo(TipeDiskon.PERSEN, "10", 1).masihAdaKuota());
        assertTrue(promo(TipeDiskon.PERSEN, "10", null).masihAdaKuota());
    }
}
