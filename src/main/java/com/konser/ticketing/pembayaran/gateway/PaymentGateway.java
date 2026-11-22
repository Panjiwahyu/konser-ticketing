package com.konser.ticketing.pembayaran.gateway;

import java.math.BigDecimal;

/** Batas ke Payment Gateway. Saat ini hanya ada implementasi simulasi. */
public interface PaymentGateway {

    /** Membuat (atau mengambil ulang) instruksi pembayaran. Aman dipanggil berulang untuk referensi yang sama. */
    InstruksiBayar createPayment(String referensi, BigDecimal nominal, String metode);

    /** Status terkini menurut gateway (dipakai admin pada validasi). */
    StatusGateway queryStatus(String referensi);
}
