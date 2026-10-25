package com.konser.ticketing.auth.service;

import com.konser.ticketing.auth.model.Role;
import com.konser.ticketing.auth.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class AppUserDetails implements UserDetails {

    private final int id;
    private final String nama;
    private final String email;
    private final String passwordHash;
    private final Role role;

    public AppUserDetails(User u) {
        this.id = u.idUser();
        this.nama = u.nama();
        this.email = u.email();
        this.passwordHash = u.password();
        this.role = u.role();
    }

    public int getId() { return id; }
    public String getNama() { return nama; }
    public boolean isAdmin() { return role == Role.ADMIN; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return email; }
}
