package com.example.mockpg.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class IdempotencyRecordTest {

    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");
    private static final Duration RETENTION = Duration.ofDays(15);
    private static final Duration PROCESSING_TIMEOUT = Duration.ofSeconds(30);

    private final IdempotencyRecord started = IdempotencyRecord.start(
            new IdempotencyScope("hash", "POST", "/v1/payments/confirm", "key-1"), "body-hash", NOW, RETENTION);

    @Test
    void matchesOnlyTheSameRequestBody() {
        assertThat(started.matches("body-hash")).isTrue();
        assertThat(started.matches("other-hash")).isFalse();
    }

    @Test
    void becomesStaleOnlyWhileInProgress() {
        assertThat(started.isStaleAt(NOW.plusSeconds(29), PROCESSING_TIMEOUT)).isFalse();
        assertThat(started.isStaleAt(NOW.plusSeconds(30), PROCESSING_TIMEOUT)).isTrue();
        assertThat(started.complete(200, "{}").isStaleAt(NOW.plusSeconds(30), PROCESSING_TIMEOUT)).isFalse();
    }

    @Test
    void expiresAfterRetention() {
        assertThat(started.isExpiredAt(NOW.plus(RETENTION).minusMillis(1))).isFalse();
        assertThat(started.isExpiredAt(NOW.plus(RETENTION))).isTrue();
    }

    @Test
    void completesOnce() {
        IdempotencyRecord completed = started.complete(200, "{}");

        assertThat(completed.status()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(completed.responseStatus()).isEqualTo(200);
        assertThatThrownBy(() -> completed.complete(200, "{}")).isInstanceOf(IllegalStateException.class);
    }
}
