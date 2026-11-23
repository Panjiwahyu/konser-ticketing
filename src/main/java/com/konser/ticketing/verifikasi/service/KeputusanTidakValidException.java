package com.konser.ticketing.verifikasi.service;

/** Isian keputusan tidak memenuhi aturan (mis. catatan penolakan kosong). */
public class KeputusanTidakValidException extends RuntimeException {
    public KeputusanTidakValidException(String pesan) {
        super(pesan);
    }
}
