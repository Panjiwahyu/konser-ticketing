package com.konser.ticketing.concert.service;

public class KategoriDuplikatException extends RuntimeException {
    public KategoriDuplikatException() {
        super("Kategori tiket sudah ada pada konser ini.");
    }
}
