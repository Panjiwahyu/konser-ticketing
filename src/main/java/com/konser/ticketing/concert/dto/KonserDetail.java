package com.konser.ticketing.concert.dto;

import java.util.List;

public record KonserDetail(int id, String nama, String tanggal, String lokasi, boolean aktif, List<TiketItem> tiket) {
}
