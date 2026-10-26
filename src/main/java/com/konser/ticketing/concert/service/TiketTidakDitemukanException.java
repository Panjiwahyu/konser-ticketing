package com.konser.ticketing.concert.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class TiketTidakDitemukanException extends RuntimeException {
    public TiketTidakDitemukanException() {
        super("Tiket tidak ditemukan.");
    }
}
