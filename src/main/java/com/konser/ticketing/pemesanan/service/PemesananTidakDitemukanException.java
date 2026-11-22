package com.konser.ticketing.pemesanan.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class PemesananTidakDitemukanException extends RuntimeException {
    public PemesananTidakDitemukanException() {
        super("Pesanan tidak ditemukan.");
    }
}
