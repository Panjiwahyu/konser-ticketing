package com.konser.ticketing.pemesanan.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Pemesanan(Integer idPemesanan, int idUser, Integer idPromo, int jumlah,
                        BigDecimal subtotal, BigDecimal potongan, BigDecimal total,
                        StatusPesanan status, LocalDateTime createdAt) {
}
