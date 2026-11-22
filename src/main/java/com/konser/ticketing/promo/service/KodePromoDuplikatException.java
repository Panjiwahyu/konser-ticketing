package com.konser.ticketing.promo.service;

public class KodePromoDuplikatException extends RuntimeException {
    public KodePromoDuplikatException() {
        super("Kode promo sudah digunakan.");
    }
}
