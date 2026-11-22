package com.konser.ticketing.common.util;

import org.springframework.dao.PessimisticLockingFailureException;

import java.util.function.Supplier;

/**
 * Mengulang satu unit kerja bila terjadi deadlock atau lock-timeout (maksimal 2 kali ulang).
 * Unit kerja harus berupa transaksi penuh yang dibuat ulang tiap percobaan, jadi pemanggilnya
 * HARUS berada di luar batas @Transactional.
 */
public final class CobaUlang {

    public static final int MAKS_ULANG = 2;

    private CobaUlang() {
    }

    public static <T> T jalankan(Supplier<T> kerja) {
        int ulang = 0;
        while (true) {
            try {
                return kerja.get();
            } catch (PessimisticLockingFailureException e) {
                if (++ulang > MAKS_ULANG) {
                    throw e;
                }
                try {
                    Thread.sleep(15L * ulang);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
