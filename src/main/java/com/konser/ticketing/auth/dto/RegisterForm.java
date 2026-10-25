package com.konser.ticketing.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RegisterForm {

    @NotBlank(message = "Nama wajib diisi.")
    @Size(max = 100, message = "Nama maksimal 100 karakter.")
    private String nama;

    @NotBlank(message = "Email wajib diisi.")
    @Email(message = "Format email tidak valid.")
    @Size(max = 100, message = "Email maksimal 100 karakter.")
    private String email;

    @NotBlank(message = "Kata sandi wajib diisi.")
    @Size(min = 8, max = 72, message = "Kata sandi 8 sampai 72 karakter.")
    private String password;

    @NotBlank(message = "Konfirmasi kata sandi wajib diisi.")
    private String konfirmasi;

    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getKonfirmasi() { return konfirmasi; }
    public void setKonfirmasi(String konfirmasi) { this.konfirmasi = konfirmasi; }
}
