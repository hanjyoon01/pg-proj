package com.example.mockpg.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final Instant NOW = Instant.parse("2026-12-04T00:00:00Z");
    private static final Duration TIMEOUT = Duration.ofMinutes(10);
    private static final Card CARD = new Card("11", "11", "43301234****123*", 0, "00000000", "신용", "개인");

    @Test
    void startsInProgressWithFullBalance() {
        Payment payment = authenticated(10_000);

        assertThat(payment.status()).isEqualTo(PaymentStatus.IN_PROGRESS);
        assertThat(payment.balanceAmount()).isEqualTo(10_000);
        assertThat(payment.approvedAt()).isNull();
        assertThat(payment.card()).isNull();
    }

    @Test
    void approveRecordsTransactionAndCard() {
        Payment approved = authenticated(10_000).approve(CARD, "tx-1", NOW.plusSeconds(5));

        assertThat(approved.status()).isEqualTo(PaymentStatus.DONE);
        assertThat(approved.approvedAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(approved.lastTransactionKey()).isEqualTo("tx-1");
        assertThat(approved.card()).isEqualTo(CARD);
    }

    @Test
    void abortKeepsFailureWithoutApproval() {
        Failure failure = new Failure("REJECT_CARD_COMPANY", "거절");

        Payment aborted = authenticated(10_000).abort(failure);

        assertThat(aborted.status()).isEqualTo(PaymentStatus.ABORTED);
        assertThat(aborted.failure()).isEqualTo(failure);
        assertThat(aborted.approvedAt()).isNull();
    }

    @Test
    void rejectsTransitionsFromFinishedStates() {
        Payment approved = authenticated(10_000).approve(CARD, "tx-1", NOW);
        Payment expired = authenticated(10_000).expire();

        assertThatThrownBy(() -> approved.approve(CARD, "tx-2", NOW))
                .isInstanceOf(InvalidPaymentTransitionException.class);
        assertThatThrownBy(approved::expire).isInstanceOf(InvalidPaymentTransitionException.class);
        assertThatThrownBy(() -> expired.approve(CARD, "tx-2", NOW))
                .isInstanceOf(InvalidPaymentTransitionException.class);
    }

    @Test
    void expiresWhenApprovalTimeoutElapses() {
        Payment payment = authenticated(10_000);

        assertThat(payment.isExpiredAt(NOW.plus(TIMEOUT).minusMillis(1), TIMEOUT)).isFalse();
        assertThat(payment.isExpiredAt(NOW.plus(TIMEOUT), TIMEOUT)).isTrue();
        assertThat(payment.approve(CARD, "tx-1", NOW).isExpiredAt(NOW.plus(TIMEOUT), TIMEOUT)).isFalse();
    }

    @Test
    void splitsTotalIntoSuppliedAmountAndRoundedVat() {
        assertThat(authenticated(11_000).vat()).isEqualTo(1_000);
        assertThat(authenticated(10_000).vat()).isEqualTo(909);
        assertThat(authenticated(10_000).suppliedAmount()).isEqualTo(9_091);
        assertThat(authenticated(105).vat()).isEqualTo(10);
    }

    private static Payment authenticated(long amount) {
        return Payment.authenticated("pk-1", "order-0001", "주문", "tosspayments", amount, "secret", null, NOW);
    }
}
