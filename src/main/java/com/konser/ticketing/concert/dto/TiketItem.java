package com.konser.ticketing.concert.dto;

import java.math.BigDecimal;

public record TiketItem(int id, String kategori, String harga, BigDecimal hargaAngka, int kuota, int sisa) {
}
