package com.konser.ticketing.pembayaran.gateway;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Gateway palsu untuk pengembangan dan demo. Status disimpan di memori (hilang saat aplikasi mati). */
@Component
public class SimulasiPaymentGateway implements PaymentGateway {

    private final Map<String, StatusGateway> status = new ConcurrentHashMap<>();

    @Override
    public InstruksiBayar createPayment(String referensi, BigDecimal nominal, String metode) {
        status.putIfAbsent(referensi, StatusGateway.BELUM_DIBAYAR);
        if ("QRIS".equals(metode)) {
            return new InstruksiBayar("Kode QRIS (simulasi)", "QRIS-SIM|" + referensi + "|" + nominal.toPlainString());
        }
        long angka = Math.floorMod(referensi.hashCode() * 7919L, 1_000_000_000_000L);
        return new InstruksiBayar("Nomor Virtual Account (simulasi)", "8808" + String.format("%012d", angka));
    }

    @Override
    public StatusGateway queryStatus(String referensi) {
        return status.getOrDefault(referensi, StatusGateway.TIDAK_DITEMUKAN);
    }

    /** Dipakai halaman simulator: mencatat hasil pembayaran seolah-olah dari sisi gateway. */
    public void catat(String referensi, StatusGateway hasil) {
        status.put(referensi, hasil);
    }
}
