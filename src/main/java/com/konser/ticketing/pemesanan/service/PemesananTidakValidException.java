package com.konser.ticketing.pemesanan.service;

public class PemesananTidakValidException extends RuntimeException {
    public PemesananTidakValidException(String pesan) {
        super(pesan);
    }
}
