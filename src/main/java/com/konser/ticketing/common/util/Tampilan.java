package com.konser.ticketing.common.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Format tampilan (rupiah dan tanggal Indonesia) agar template tidak memuat logika. */
public final class Tampilan {

    private static final Locale ID = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter TANGGAL = DateTimeFormatter.ofPattern("d MMMM yyyy, HH.mm", ID);

    private static final String[] BULAN = {"JAN", "FEB", "MAR", "APR", "MEI", "JUN", "JUL", "AGU", "SEP", "OKT", "NOV", "DES"};
    private static final String[] ILUSTRASI = {"kaset", "vinil", "radio", "mik"};
    private static final String[] LATAR_KARTU = {"#d9e8f4", "#efe6d2", "#d4e7d1", "#f6e5dc"};
    private static final String[] LATAR_ART = {"#a9d2ee", "#ebdfc6", "#bcd9b8", "#f2d9cc"};

    private Tampilan() {
    }

    /** Tanggal ringkas untuk kartu konser, mis. 05.DES */
    public static String tanggalPendek(LocalDateTime t) {
        return String.format("%02d.%s", t.getDayOfMonth(), BULAN[t.getMonthValue() - 1]);
    }

    /** Ilustrasi konser (kaset, vinil, radio, mik) dipilih tetap dari id agar konser yang sama selalu bergambar sama. */
    public static String ilustrasi(int idKonser) {
        return ILUSTRASI[Math.floorMod(idKonser, ILUSTRASI.length)];
    }

    public static String latarKartu(int idKonser) {
        return LATAR_KARTU[Math.floorMod(idKonser, LATAR_KARTU.length)];
    }

    public static String latarArt(int idKonser) {
        return LATAR_ART[Math.floorMod(idKonser, LATAR_ART.length)];
    }

    public static String rupiah(BigDecimal nilai) {
        DecimalFormatSymbols s = new DecimalFormatSymbols(ID);
        s.setGroupingSeparator('.');
        return "Rp " + new DecimalFormat("#,##0", s).format(nilai);
    }

    public static String tanggal(LocalDateTime t) {
        return t.format(TANGGAL);
    }
}
