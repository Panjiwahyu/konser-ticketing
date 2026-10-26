package com.konser.ticketing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** Satu sumber waktu aplikasi, mudah diganti di test. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
