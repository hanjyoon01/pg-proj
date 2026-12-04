package com.example.mockpg.idempotency;

import java.time.Duration;
import java.time.Instant;

public record IdempotencyRecord(
        IdempotencyScope scope,
        String requestHash,
        IdempotencyStatus status,
        Integer responseStatus,
        String responseBody,
        Instant lockedAt,
        Instant expiresAt) {

    public static IdempotencyRecord start(IdempotencyScope scope, String requestHash, Instant now,
            Duration retention) {
        return new IdempotencyRecord(scope, requestHash, IdempotencyStatus.IN_PROGRESS, null, null,
                now, now.plus(retention));
    }

    public boolean matches(String otherRequestHash) {
        return requestHash.equals(otherRequestHash);
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** 처리 중인 채로 오래 남은 기록. 처리하던 쪽이 중단된 것으로 본다. */
    public boolean isStaleAt(Instant now, Duration processingTimeout) {
        return status == IdempotencyStatus.IN_PROGRESS && !now.isBefore(lockedAt.plus(processingTimeout));
    }

    public IdempotencyRecord complete(int httpStatus, String body) {
        if (status != IdempotencyStatus.IN_PROGRESS) {
            throw new IllegalStateException("이미 완료된 멱등 기록");
        }
        return new IdempotencyRecord(scope, requestHash, IdempotencyStatus.COMPLETED, httpStatus, body,
                lockedAt, expiresAt);
    }
}
