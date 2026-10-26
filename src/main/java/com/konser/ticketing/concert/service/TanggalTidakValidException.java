package com.konser.ticketing.concert.service;

public class TanggalTidakValidException extends RuntimeException {
    public TanggalTidakValidException() {
        super("Tanggal konser harus di masa depan.");
    }
}
