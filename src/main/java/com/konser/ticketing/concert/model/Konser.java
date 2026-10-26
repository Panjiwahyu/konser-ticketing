package com.konser.ticketing.concert.model;

import java.time.LocalDateTime;

public record Konser(Integer idKonser, String nama, LocalDateTime tanggal, String lokasi, StatusKonser status) {
}
