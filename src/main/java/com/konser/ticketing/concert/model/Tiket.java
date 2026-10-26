package com.konser.ticketing.concert.model;

import java.math.BigDecimal;

public record Tiket(Integer idTiket, int idKonser, String kategori, BigDecimal harga, int kuota) {
}
