package com.konser.ticketing.auth.service;

import com.konser.ticketing.auth.model.User;
import com.konser.ticketing.auth.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DbUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public DbUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User u = users.findByEmail(AuthService.normalisasi(email))
                .orElseThrow(() -> new UsernameNotFoundException("Email tidak ditemukan"));
        return new AppUserDetails(u);
    }
}
