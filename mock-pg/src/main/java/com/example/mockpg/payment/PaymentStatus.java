package com.example.mockpg.payment;

/** 토스 카드 결제 상태 (docs/spec/02 4절). 모의 PG의 결제는 인증을 마친 IN_PROGRESS부터 만들어진다. */
public enum PaymentStatus {
    READY,
    IN_PROGRESS,
    DONE,
    PARTIAL_CANCELED,
    CANCELED,
    ABORTED,
    EXPIRED;

    /** 취소 전이는 취소 API를 만드는 3단계에서 추가한다. */
    public boolean canTransitionTo(PaymentStatus next) {
        return switch (this) {
            case READY -> next == IN_PROGRESS || next == EXPIRED;
            case IN_PROGRESS -> next == DONE || next == ABORTED || next == EXPIRED;
            case DONE, PARTIAL_CANCELED, CANCELED, ABORTED, EXPIRED -> false;
        };
    }
}
