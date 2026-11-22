package com.konser.ticketing.promo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class PromoTidakDitemukanException extends RuntimeException {
    public PromoTidakDitemukanException() {
        super("Promo tidak ditemukan.");
    }
}
