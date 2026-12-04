package com.example.mockpg.idempotency;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReplayPolicyTest {

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "200, -, true",
            "400, INVALID_REQUEST, true",
            "403, REJECT_CARD_PAYMENT, true",
            "404, NOT_FOUND_PAYMENT_SESSION, true",
            "400, PROVIDER_ERROR, false",
            "401, UNAUTHORIZED_KEY, false",
            "409, IDEMPOTENT_REQUEST_PROCESSING, false",
            "422, IDEMPOTENCY_KEY_REUSED, false",
            "500, FAILED_INTERNAL_SYSTEM_PROCESSING, false"
    })
    void storesSuccessAndDeterministicClientErrors(int status, String code, boolean expected) {
        assertThat(ReplayPolicy.isReplayable(status, code)).isEqualTo(expected);
    }
}
