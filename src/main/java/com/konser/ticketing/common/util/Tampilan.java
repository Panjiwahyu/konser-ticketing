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

    private Tampilan() {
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
