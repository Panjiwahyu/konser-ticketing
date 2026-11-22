package com.konser.ticketing.pembayaran.model;

import java.time.LocalDateTime;

public record Pembayaran(Integer idPembayaran, int idPemesanan, String metode, String referensiGateway,
                         StatusBayar status, LocalDateTime paidAt) {
}
