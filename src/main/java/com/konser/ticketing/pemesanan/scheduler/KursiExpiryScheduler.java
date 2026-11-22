package com.konser.ticketing.pemesanan.scheduler;

import com.konser.ticketing.pemesanan.service.PemesananService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Tugas terjadwal: melepas kursi Pending yang batas kuncinya lewat dan membatalkan pesanannya. */
@Component
@ConditionalOnProperty(name = "ticketing.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class KursiExpiryScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(KursiExpiryScheduler.class);

    private final PemesananService service;

    public KursiExpiryScheduler(PemesananService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${ticketing.expiry-interval-ms:30000}")
    public void lepasKursiKedaluwarsa() {
        try {
            int n = service.lepasKedaluwarsa();
            if (n > 0) {
                LOG.info("{} pesanan kedaluwarsa dibatalkan, kursi dilepas.", n);
            }
        } catch (RuntimeException e) {
            LOG.warn("Pelepasan kursi kedaluwarsa gagal: {}", e.toString());
        }
    }
}
