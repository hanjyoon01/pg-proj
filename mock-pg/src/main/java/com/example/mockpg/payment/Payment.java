package com.example.mockpg.payment;

import java.time.Duration;
import java.time.Instant;

/** 모의 PG의 결제. 상태를 바꾸는 메서드는 새 객체를 돌려준다. */
public record Payment(
        String paymentKey,
        String orderId,
        String orderName,
        String mId,
        PaymentStatus status,
        long totalAmount,
        long balanceAmount,
        Instant requestedAt,
        Instant approvedAt,
        String lastTransactionKey,
        String secret,
        RejectCode rejectCode,
        Card card,
        Failure failure) {

    /** 인증을 마친 결제. requestedAt이 승인 만료 시간의 기준이다. */
    public static Payment authenticated(String paymentKey, String orderId, String orderName, String mId,
            long amount, String secret, RejectCode rejectCode, Instant now) {
        return new Payment(paymentKey, orderId, orderName, mId, PaymentStatus.IN_PROGRESS, amount, amount,
                now, null, null, secret, rejectCode, null, null);
    }

    public boolean isExpiredAt(Instant now, Duration approvalTimeout) {
        return status == PaymentStatus.IN_PROGRESS && !now.isBefore(requestedAt.plus(approvalTimeout));
    }

    public Payment approve(Card approvedCard, String transactionKey, Instant now) {
        requireTransitionTo(PaymentStatus.DONE);
        return new Payment(paymentKey, orderId, orderName, mId, PaymentStatus.DONE, totalAmount, balanceAmount,
                requestedAt, now, transactionKey, secret, rejectCode, approvedCard, null);
    }

    public Payment abort(Failure cause) {
        requireTransitionTo(PaymentStatus.ABORTED);
        return withUnapproved(PaymentStatus.ABORTED, cause);
    }

    public Payment expire() {
        requireTransitionTo(PaymentStatus.EXPIRED);
        return withUnapproved(PaymentStatus.EXPIRED, null);
    }

    /** 부가세는 전액 과세로 보고 총액의 1/11을 반올림한다. */
    public long vat() {
        return (totalAmount * 2 + 11) / 22;
    }

    public long suppliedAmount() {
        return totalAmount - vat();
    }

    private Payment withUnapproved(PaymentStatus next, Failure cause) {
        return new Payment(paymentKey, orderId, orderName, mId, next, totalAmount, balanceAmount,
                requestedAt, null, null, secret, rejectCode, null, cause);
    }

    private void requireTransitionTo(PaymentStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new InvalidPaymentTransitionException(status, next);
        }
    }
}
