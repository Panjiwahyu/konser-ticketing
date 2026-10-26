package com.konser.ticketing.concert.service;

public class TiketSudahDipesanException extends RuntimeException {
    public TiketSudahDipesanException() {
        super("Kategori tiket sudah pernah dipesan dan tidak dapat dihapus.");
    }
}
