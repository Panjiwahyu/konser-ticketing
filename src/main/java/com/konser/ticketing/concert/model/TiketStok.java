package com.konser.ticketing.concert.model;

/** Tiket beserta jumlah kursi berstatus Tersedia (sisa dihitung dari kursi, bukan disimpan). */
public record TiketStok(Tiket tiket, int sisa) {
}
