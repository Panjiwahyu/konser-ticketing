package com.konser.ticketing.laporan.service;

public class PeriodeTidakValidException extends RuntimeException {
    public PeriodeTidakValidException(String pesan) {
        super(pesan);
    }
}
