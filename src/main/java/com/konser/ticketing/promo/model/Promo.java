package com.konser.ticketing.promo.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** Aturan diskon. kuota null berarti tanpa batas. */
public record Promo(Integer idPromo, String kode, TipeDiskon tipe, BigDecimal nilai,
                    LocalDate berlakuMulai, LocalDate berlakuSampai, Integer kuota) {

    /** Masa berlaku inklusif: hari pertama dan hari terakhir masih berlaku. */
    public boolean berlakuPada(LocalDate hari) {
        return !hari.isBefore(berlakuMulai) && !hari.isAfter(berlakuSampai);
    }

    public boolean sudahKedaluwarsa(LocalDate hari) {
        return hari.isAfter(berlakuSampai);
    }

    public boolean belumBerlaku(LocalDate hari) {
        return hari.isBefore(berlakuMulai);
    }

    public boolean masihAdaKuota() {
        return kuota == null || kuota > 0;
    }

    /** Potongan harga. Tidak pernah negatif dan tidak pernah melebihi subtotal. */
    public BigDecimal hitungDiskon(BigDecimal subtotal) {
        if (subtotal == null || subtotal.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal diskon = tipe == TipeDiskon.PERSEN
                ? subtotal.multiply(nilai).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : nilai.setScale(2, RoundingMode.HALF_UP);
        return diskon.min(subtotal).setScale(2, RoundingMode.HALF_UP);
    }
}
