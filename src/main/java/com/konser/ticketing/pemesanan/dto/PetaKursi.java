package com.konser.ticketing.pemesanan.dto;

import java.util.List;

public record PetaKursi(int idKonser, int idTiket, String namaKonser, String kategori, String harga,
                        int maksKursi, int tersedia, List<KursiTampil> kursi) {
}
