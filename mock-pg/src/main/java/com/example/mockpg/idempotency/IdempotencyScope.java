package com.example.mockpg.idempotency;

/** 멱등키의 범위: API 키 + 메서드 + 경로 + 키 값. API 키는 원문 대신 SHA-256 해시를 쓴다. */
public record IdempotencyScope(String apiKeyHash, String method, String path, String key) {
}
