package com.konser.ticketing.verifikasi.service;

/** Transaksi sudah diputuskan (mis. oleh admin lain yang menekan lebih dulu) atau tidak sedang menunggu verifikasi. */
public class KeputusanSudahDiambilException extends RuntimeException {
    public KeputusanSudahDiambilException() {
        super("Transaksi ini sudah diputuskan oleh admin lain atau tidak lagi menunggu verifikasi.");
    }
}
