package com.konser.ticketing.pemesanan.service;

import com.konser.ticketing.pemesanan.dto.RiwayatTampil;
import com.konser.ticketing.pemesanan.model.BarisRiwayat;
import com.konser.ticketing.pemesanan.model.StatusPesanan;
import com.konser.ticketing.pemesanan.repository.RiwayatPesananRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RiwayatServiceTest {

    static BarisRiwayat baris(int id, StatusPesanan s, String trx) {
        return new BarisRiwayat(id, "Senja", LocalDateTime.of(2026, 12, 5, 19, 0), 2, new BigDecimal("1000000.00"),
                s, trx, LocalDateTime.of(2026, 11, 22, 10, 0));
    }

    @Test
    void meneruskanIdPenggunaDanMemformatBaris() {
        int[] dipakai = new int[1];
        RiwayatPesananRepository repo = (idUser, batas) -> {
            dipakai[0] = idUser;
            return List.of(baris(7, StatusPesanan.DIBAYAR, "Sukses"));
        };
        List<RiwayatTampil> hasil = new RiwayatService(repo).riwayat(5);
        assertEquals(5, dipakai[0]);
        RiwayatTampil r = hasil.get(0);
        assertEquals(7, r.id());
        assertEquals("Dibayar", r.status());
        assertEquals("b-ok", r.kelasBadge());
        assertTrue(r.punyaTiket());
        assertEquals("Sukses", r.pembayaran());
        assertTrue(r.total().contains("1.000.000"));
    }

    @Test
    void labelStatusSesuaiKondisi() {
        assertEquals("Menunggu Verifikasi", RiwayatService.tampil(baris(1, StatusPesanan.MENUNGGU_PEMBAYARAN, "Perlu Verifikasi")).status());
        assertEquals("Menunggu Pembayaran", RiwayatService.tampil(baris(1, StatusPesanan.MENUNGGU_PEMBAYARAN, null)).status());
        assertEquals("-", RiwayatService.tampil(baris(1, StatusPesanan.MENUNGGU_PEMBAYARAN, null)).pembayaran());
        assertEquals("b-err", RiwayatService.tampil(baris(1, StatusPesanan.DIBATALKAN, "Gagal")).kelasBadge());
        assertFalse(RiwayatService.tampil(baris(1, StatusPesanan.DIBATALKAN, "Gagal")).punyaTiket());
    }
}
