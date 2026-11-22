package com.konser.ticketing.pembayaran.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class TransaksiTidakDitemukanException extends RuntimeException {
    public TransaksiTidakDitemukanException() {
        super("Transaksi tidak ditemukan.");
    }
}
