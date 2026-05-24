package com.igirepay.idempotency.store;

import com.igirepay.idempotency.model.PaymentRequest;
import com.igirepay.idempotency.model.PaymentResponse;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public class IdempotencyRecord {
    private final PaymentRequest request;
    private final CompletableFuture<PaymentOutcome> future;
    private final Instant createdAt;

    public IdempotencyRecord(PaymentRequest request) {
        this.request = request;
        this.future = new CompletableFuture<>();
        this.createdAt = Instant.now();
    }

    public PaymentRequest getRequest() {
        return request;
    }

    public CompletableFuture<PaymentOutcome> getFuture() {
        return future;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public static class PaymentOutcome {
        private final PaymentResponse response;
        private final HttpStatus status;
        private final boolean cacheHit;

        public PaymentOutcome(PaymentResponse response, HttpStatus status, boolean cacheHit) {
            this.response = response;
            this.status = status;
            this.cacheHit = cacheHit;
        }

        public PaymentResponse getResponse() {
            return response;
        }

        public HttpStatus getStatus() {
            return status;
        }

        public boolean isCacheHit() {
            return cacheHit;
        }
    }
}
