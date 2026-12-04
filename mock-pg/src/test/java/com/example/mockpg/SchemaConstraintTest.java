package com.example.mockpg;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class SchemaConstraintTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void rejectsDuplicatedOrderId() {
        insertPayment("pk-1", "order-0001", "IN_PROGRESS", 1000);

        assertThatThrownBy(() -> insertPayment("pk-2", "order-0001", "IN_PROGRESS", 1000))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void rejectsBalanceAboveTotal() {
        assertThatThrownBy(() -> insertPayment("pk-1", "order-0001", "IN_PROGRESS", 1001))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDoneWithoutApproval() {
        assertThatThrownBy(() -> insertPayment("pk-1", "order-0001", "DONE", 1000))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsSameIdempotencyKeyInSameScope() {
        insertIdempotencyKey("IN_PROGRESS");

        assertThatThrownBy(() -> insertIdempotencyKey("IN_PROGRESS")).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void rejectsCompletedKeyWithoutResponse() {
        assertThatThrownBy(() -> insertIdempotencyKey("COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertPayment(String paymentKey, String orderId, String status, long balance) {
        jdbc.update("""
                INSERT INTO payment (payment_key, order_id, order_name, m_id, status, total_amount,
                                     balance_amount, requested_at, secret)
                VALUES (?, ?, 'name', 'mid', ?, 1000, ?, now(), 'secret')
                """, paymentKey, orderId, status, balance);
    }

    private void insertIdempotencyKey(String status) {
        jdbc.update("""
                INSERT INTO idempotency_key (api_key_hash, method, path, idem_key, request_hash, status,
                                             locked_at, expires_at)
                VALUES (repeat('a', 64), 'POST', '/v1/payments/confirm', 'key-1', repeat('b', 64), ?, now(), now())
                """, status);
    }
}
