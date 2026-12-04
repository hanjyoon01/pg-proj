package com.example.mockpg.payment;

public record Card(
        String issuerCode,
        String acquirerCode,
        String number,
        int installmentPlanMonths,
        String approveNo,
        String cardType,
        String ownerType) {
}
