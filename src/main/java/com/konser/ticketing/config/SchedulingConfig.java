package com.konser.ticketing.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Penjadwalan bisa dimatikan (ticketing.scheduler.enabled=false), mis. pada test konkurensi. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "ticketing.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
