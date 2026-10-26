package com.konser.ticketing.concert.model;

import java.math.BigDecimal;

public record KonserRingkasan(Konser konser, BigDecimal hargaMulai, int sisa) {
}
