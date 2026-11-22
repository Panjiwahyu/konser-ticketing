package com.konser.ticketing.pemesanan.service;

import java.util.List;

public class KursiTidakTersediaException extends RuntimeException {
    public KursiTidakTersediaException(List<String> nomor) {
        super("Kursi " + String.join(", ", nomor) + " sudah tidak tersedia. Silakan pilih kursi lain.");
    }
}
