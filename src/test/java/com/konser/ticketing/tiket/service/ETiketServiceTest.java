package com.konser.ticketing.tiket.service;

import com.konser.ticketing.tiket.model.TiketRincian;
import com.konser.ticketing.tiket.repository.TiketCetakRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ETiketServiceTest {

    final List<TiketRincian> data = new ArrayList<>();
    ETiketService service;

    @BeforeEach
    void siapkan() {
        TiketCetakRepository repo = new TiketCetakRepository() {
            public Optional<TiketRincian> findByKode(String kode) {
                return data.stream().filter(t -> t.kode().equals(kode)).findFirst();
            }

            public List<TiketRincian> byPemesanan(int id) {
                return data.stream().filter(t -> t.idPemesanan() == id).toList();
            }
        };
        service = new ETiketService(repo);
        data.add(new TiketRincian("TKT-AAA", "A1", "VIP", "Senja", LocalDateTime.of(2026, 12, 5, 19, 0),
                "Bandung", 1, "Budi", 10, LocalDateTime.of(2026, 11, 23, 5, 0)));
    }

    @Test
    void pemilikBolehMengunduhPdfDanMelihatQr() {
        byte[] pdf = service.pdf(1, "TKT-AAA");
        assertEquals("%PDF-", new String(pdf, 0, 5, StandardCharsets.ISO_8859_1));
        assertTrue(service.qrSvg(1, "TKT-AAA").startsWith("<svg"));
        assertEquals("A1", service.milik(1, "TKT-AAA").nomorKursi());
    }

    @Test
    void penggunaLainDitolakDenganGalatYangSamaDenganTiketTidakAda() {
        ETiketTidakDitemukanException orangLain = assertThrows(ETiketTidakDitemukanException.class,
                () -> service.pdf(2, "TKT-AAA"));
        ETiketTidakDitemukanException tidakAda = assertThrows(ETiketTidakDitemukanException.class,
                () -> service.pdf(1, "TKT-TIDAK-ADA"));
        assertEquals(tidakAda.getMessage(), orangLain.getMessage());
        assertThrows(ETiketTidakDitemukanException.class, () -> service.qrSvg(2, "TKT-AAA"));
        assertThrows(ETiketTidakDitemukanException.class, () -> service.milik(2, "TKT-AAA"));
    }
}
