package com.konser.ticketing.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Jam yang bisa dimajukan di test (untuk kedaluwarsa kursi). */
public class MutableClock extends Clock {

    private Instant sekarang;
    private final ZoneId zona;

    public MutableClock(Instant awal, ZoneId zona) {
        this.sekarang = awal;
        this.zona = zona;
    }

    public void maju(Duration d) {
        sekarang = sekarang.plus(d);
    }

    @Override public ZoneId getZone() { return zona; }
    @Override public Clock withZone(ZoneId z) { return new MutableClock(sekarang, z); }
    @Override public Instant instant() { return sekarang; }
}
