package com.konser.ticketing.concert.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class TiketForm {

    @NotBlank(message = "Kategori wajib diisi.")
    @Size(max = 50, message = "Kategori maksimal 50 karakter.")
    private String kategori;

    @NotNull(message = "Harga wajib diisi.")
    @DecimalMin(value = "1", message = "Harga harus lebih dari 0.")
    @Digits(integer = 10, fraction = 2, message = "Format harga tidak valid.")
    private BigDecimal harga;

    @NotNull(message = "Kuota wajib diisi.")
    @Min(value = 1, message = "Kuota minimal 1.")
    @Max(value = 500, message = "Kuota maksimal 500.")
    private Integer kuota;

    public String getKategori() { return kategori; }
    public void setKategori(String kategori) { this.kategori = kategori; }
    public BigDecimal getHarga() { return harga; }
    public void setHarga(BigDecimal harga) { this.harga = harga; }
    public Integer getKuota() { return kuota; }
    public void setKuota(Integer kuota) { this.kuota = kuota; }
}
