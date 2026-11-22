package com.konser.ticketing.promo.service;

/** Aturan bisnis promo yang dilanggar; field menunjuk kolom form yang bermasalah. */
public class PromoTidakValidException extends RuntimeException {

    private final String field;

    public PromoTidakValidException(String field, String pesan) {
        super(pesan);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
