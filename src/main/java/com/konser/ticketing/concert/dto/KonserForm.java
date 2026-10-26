package com.konser.ticketing.concert.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

public class KonserForm {

    @NotBlank(message = "Nama konser wajib diisi.")
    @Size(max = 150, message = "Nama maksimal 150 karakter.")
    private String nama;

    @NotNull(message = "Tanggal dan jam wajib diisi.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime tanggal;

    @NotBlank(message = "Lokasi wajib diisi.")
    @Size(max = 200, message = "Lokasi maksimal 200 karakter.")
    private String lokasi;

    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }
    public LocalDateTime getTanggal() { return tanggal; }
    public void setTanggal(LocalDateTime tanggal) { this.tanggal = tanggal; }
    public String getLokasi() { return lokasi; }
    public void setLokasi(String lokasi) { this.lokasi = lokasi; }
}
