package com.konser.ticketing.tiket.model;

import java.time.LocalDateTime;

/** Data lengkap satu e-ticket untuk ditampilkan atau dicetak. */
public record TiketRincian(String kode, String nomorKursi, String kategori, String namaKonser,
                           LocalDateTime tanggalKonser, String lokasi, int idUser, String namaPemilik,
                           int idPemesanan, LocalDateTime diterbitkan) {
}
