package com.example.mockpg.payment;

public class InvalidPaymentTransitionException extends RuntimeException {

    public InvalidPaymentTransitionException(PaymentStatus from, PaymentStatus to) {
        super("허용되지 않는 상태 전이: " + from + " -> " + to);
    }
}
