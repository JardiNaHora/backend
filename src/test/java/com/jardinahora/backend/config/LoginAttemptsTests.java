package com.jardinahora.backend.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptsTests {

    private Instant now = Instant.EPOCH;
    private final LoginAttempts attempts = new LoginAttempts(new Clock() {
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    });

    private void fail(int times) {
        for (int i = 0; i < times; i++) attempts.failed("Ana@exemplo.test", "10.0.0.1");
    }

    @Test
    void blocksOnlyThatPersonFromThatAddress() {
        fail(4);
        assertThat(attempts.blocked("ana@exemplo.test", "10.0.0.1")).isFalse();
        fail(1);
        assertThat(attempts.blocked(" ana@exemplo.test ", "10.0.0.1")).isTrue();
        assertThat(attempts.blocked("ana@exemplo.test", "10.0.0.2")).isFalse();
        assertThat(attempts.blocked("leo@exemplo.test", "10.0.0.1")).isFalse();
    }

    @Test
    void waitEndsAndTheCountStartsAgain() {
        fail(5);
        now = now.plus(Duration.ofMinutes(15));
        assertThat(attempts.blocked("ana@exemplo.test", "10.0.0.1")).isFalse();
        fail(1);
        assertThat(attempts.blocked("ana@exemplo.test", "10.0.0.1")).isFalse();
    }

    @Test
    void enteringClearsTheCount() {
        fail(4);
        attempts.succeeded("ana@exemplo.test", "10.0.0.1");
        fail(4);
        assertThat(attempts.blocked("ana@exemplo.test", "10.0.0.1")).isFalse();
    }
}
