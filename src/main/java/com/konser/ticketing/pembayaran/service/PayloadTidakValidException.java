package com.konser.ticketing.pembayaran.service;

public class PayloadTidakValidException extends RuntimeException {
    public PayloadTidakValidException(String pesan) {
        super(pesan);
    }
}
