package com.example.mockpg.idempotency;

import java.util.Set;

/** 첫 응답을 저장해 재생할지 정한다 (docs/spec/02 7-2절). 저장하지 않는 응답은 같은 키로 다시 처리한다. */
public final class ReplayPolicy {

    private static final Set<Integer> EXCLUDED_STATUSES = Set.of(401, 409, 422);
    private static final String TRANSIENT_CODE = "PROVIDER_ERROR";

    private ReplayPolicy() {
    }

    /** errorCode는 성공 응답이면 null이다. */
    public static boolean isReplayable(int httpStatus, String errorCode) {
        boolean successOrClientError = (httpStatus >= 200 && httpStatus < 300)
                || (httpStatus >= 400 && httpStatus < 500);
        return successOrClientError
                && !EXCLUDED_STATUSES.contains(httpStatus)
                && !TRANSIENT_CODE.equals(errorCode);
    }
}
