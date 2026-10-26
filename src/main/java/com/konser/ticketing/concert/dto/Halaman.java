package com.konser.ticketing.concert.dto;

import java.util.List;

public record Halaman<T>(List<T> item, int halaman, int totalHalaman, int total) {
}
