package com.konser.ticketing.verifikasi.model;

import java.time.LocalDateTime;

public record LogVerifikasi(int idLog, int idTransaksi, String namaAdmin, Keputusan keputusan, String catatan,
                            String statusGateway, LocalDateTime waktu) {
}
