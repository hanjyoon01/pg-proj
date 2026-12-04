package com.example.mockpg.payment;

/** 인증 요청에서 지정해 승인 때 재현하는 카드 거절 (docs/spec/02 7-2절). */
public enum RejectCode {
    REJECT_CARD_PAYMENT,
    REJECT_CARD_COMPANY
}
