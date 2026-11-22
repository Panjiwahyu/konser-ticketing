package com.konser.ticketing.pembayaran.service;

public class PembayaranTidakValidException extends RuntimeException {
    public PembayaranTidakValidException(String pesan) {
        super(pesan);
    }
}
