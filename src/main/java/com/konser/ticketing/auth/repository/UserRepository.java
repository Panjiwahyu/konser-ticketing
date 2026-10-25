package com.konser.ticketing.auth.repository;

import com.konser.ticketing.auth.model.User;

import java.util.Optional;

public interface UserRepository {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Menyimpan user baru dan mengembalikan id_user yang dibuat. */
    int insert(User user);
}
