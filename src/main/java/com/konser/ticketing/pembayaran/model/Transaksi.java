package com.konser.ticketing.pembayaran.model;

import java.time.LocalDateTime;

public record Transaksi(Integer idTransaksi, int idPemesanan, LocalDateTime tanggal, StatusTransaksi status,
                        String alasanVerifikasi, SumberFinalisasi sumber, Integer idAdmin, String catatan,
                        LocalDateTime finalizedAt) {
}
