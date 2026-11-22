package com.konser.ticketing.pemesanan.model;

import java.time.LocalDateTime;

public record KursiBaris(int idKursi, int idTiket, String nomor, StatusKursi status, LocalDateTime lockedUntil) {
}
