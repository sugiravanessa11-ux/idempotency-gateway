package com.igirepay.idempotency.model;

public class PaymentResponse {
    private final String status;

    public PaymentResponse(String status) {
        this.status = status;
    }

    public String getStatus() {
        return status;
    }
}
