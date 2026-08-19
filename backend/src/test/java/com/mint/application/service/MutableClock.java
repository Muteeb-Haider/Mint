package com.mint.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A settable {@link Clock} for deterministically testing time-dependent behavior (quote expiry, TTLs). */
final class MutableClock extends Clock {

    private Instant instant;

    MutableClock(Instant instant) {
        this.instant = instant;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        throw new UnsupportedOperationException("not needed for tests");
    }

    @Override
    public Instant instant() {
        return instant;
    }

    void advance(Duration duration) {
        instant = instant.plus(duration);
    }

    void set(Instant newInstant) {
        instant = newInstant;
    }
}
