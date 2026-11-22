package com.konser.ticketing.promo.dto;

import com.konser.ticketing.promo.model.Promo;

import java.math.BigDecimal;

/** Hasil pengecekan kode promo untuk checkout. Promo yang ditolak tidak menghentikan checkout. */
public record HasilPromo(Promo promo, BigDecimal potongan, boolean valid, String pesan) {

    public static HasilPromo tanpaKode() {
        return new HasilPromo(null, BigDecimal.ZERO.setScale(2), false, null);
    }

    public static HasilPromo ditolak(String pesan) {
        return new HasilPromo(null, BigDecimal.ZERO.setScale(2), false, pesan);
    }

    public static HasilPromo berlaku(Promo promo, BigDecimal potongan) {
        return new HasilPromo(promo, potongan, true, "Promo " + promo.kode() + " diterapkan.");
    }
}
