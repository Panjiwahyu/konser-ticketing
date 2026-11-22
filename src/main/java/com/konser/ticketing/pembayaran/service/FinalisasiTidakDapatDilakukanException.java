package com.konser.ticketing.pembayaran.service;

/** Keputusan admin tidak bisa diterapkan (mis. kursi sudah dijual ke orang lain). */
public class FinalisasiTidakDapatDilakukanException extends RuntimeException {
    public FinalisasiTidakDapatDilakukanException(String pesan) {
        super(pesan);
    }
}
