package com.konser.ticketing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/gateway/callback"))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/img/**", "/error").permitAll()
                .requestMatchers("/", "/ui-kit", "/login", "/register").permitAll()
                .requestMatchers("/api/gateway/callback").permitAll()   // diamankan tanda tangan HMAC
                .requestMatchers("/konser/*/tiket/**").authenticated()
                .requestMatchers("/konser", "/konser/**").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler((request, response, authentication) -> {
                    boolean admin = authentication.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
                    if (admin) {
                        response.sendRedirect(request.getContextPath() + "/admin");
                    } else {
                        // pelanggan kembali ke halaman yang tadi dituju (mis. pilih kursi), bila ada
                        SavedRequestAwareAuthenticationSuccessHandler tujuan = new SavedRequestAwareAuthenticationSuccessHandler();
                        tujuan.setDefaultTargetUrl("/");
                        tujuan.onAuthenticationSuccess(request, response, authentication);
                    }
                })
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll());
        return http.build();
    }
}
