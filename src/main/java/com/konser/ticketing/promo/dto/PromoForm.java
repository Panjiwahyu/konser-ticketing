package com.konser.ticketing.promo.dto;

import com.konser.ticketing.promo.model.TipeDiskon;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public class PromoForm {

    @NotBlank(message = "Kode promo wajib diisi.")
    @Size(max = 30, message = "Kode maksimal 30 karakter.")
    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "Kode hanya boleh huruf, angka, - dan _.")
    private String kode;

    @NotNull(message = "Tipe diskon wajib dipilih.")
    private TipeDiskon tipe;

    @NotNull(message = "Nilai diskon wajib diisi.")
    @DecimalMin(value = "0.01", message = "Nilai diskon harus lebih dari 0.")
    @Digits(integer = 10, fraction = 2, message = "Format nilai diskon tidak valid.")
    private BigDecimal nilai;

    @NotNull(message = "Tanggal mulai wajib diisi.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate berlakuMulai;

    @NotNull(message = "Tanggal berakhir wajib diisi.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate berlakuSampai;

    @Min(value = 1, message = "Kuota minimal 1 (kosongkan bila tanpa batas).")
    private Integer kuota;

    public String getKode() { return kode; }
    public void setKode(String kode) { this.kode = kode; }
    public TipeDiskon getTipe() { return tipe; }
    public void setTipe(TipeDiskon tipe) { this.tipe = tipe; }
    public BigDecimal getNilai() { return nilai; }
    public void setNilai(BigDecimal nilai) { this.nilai = nilai; }
    public LocalDate getBerlakuMulai() { return berlakuMulai; }
    public void setBerlakuMulai(LocalDate berlakuMulai) { this.berlakuMulai = berlakuMulai; }
    public LocalDate getBerlakuSampai() { return berlakuSampai; }
    public void setBerlakuSampai(LocalDate berlakuSampai) { this.berlakuSampai = berlakuSampai; }
    public Integer getKuota() { return kuota; }
    public void setKuota(Integer kuota) { this.kuota = kuota; }
}
