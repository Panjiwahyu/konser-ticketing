package com.konser.ticketing.tiket.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Tiket tidak ada, atau bukan milik pengguna yang meminta (keduanya dilaporkan sama: 404). */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ETiketTidakDitemukanException extends RuntimeException {
    public ETiketTidakDitemukanException() {
        super("Tiket tidak ditemukan.");
    }
}
