package com.konser.ticketing.auth.service;

public class EmailSudahTerdaftarException extends RuntimeException {
    public EmailSudahTerdaftarException(String email) {
        super("Email sudah terdaftar: " + email);
    }
}
