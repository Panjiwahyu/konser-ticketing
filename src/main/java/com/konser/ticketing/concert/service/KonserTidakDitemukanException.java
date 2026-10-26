package com.konser.ticketing.concert.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class KonserTidakDitemukanException extends RuntimeException {
    public KonserTidakDitemukanException() {
        super("Konser tidak ditemukan.");
    }
}
