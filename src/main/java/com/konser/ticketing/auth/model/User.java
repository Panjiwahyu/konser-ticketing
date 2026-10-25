package com.konser.ticketing.auth.model;

import java.time.LocalDateTime;

public record User(
        Integer idUser,
        String nama,
        String email,
        String password,
        Role role,
        LocalDateTime createdAt) {
}
