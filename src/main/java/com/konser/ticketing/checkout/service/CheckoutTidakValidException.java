package com.konser.ticketing.checkout.service;

public class CheckoutTidakValidException extends RuntimeException {
    public CheckoutTidakValidException(String pesan) {
        super(pesan);
    }
}
