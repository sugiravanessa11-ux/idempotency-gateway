package com.igirepay.idempotency.service;

import com.igirepay.idempotency.model.PaymentRequest;
import com.igirepay.idempotency.model.PaymentResponse;
import com.igirepay.idempotency.store.IdempotencyRecord;
import com.igirepay.idempotency.store.IdempotencyRecord.PaymentOutcome;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class IdempotencyService {
    private static final Duration RECORD_TTL = Duration.ofMinutes(10);
    private final ConcurrentHashMap<String, IdempotencyRecord> store = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor = Executors.newSingleThreadScheduledExecutor();

    public IdempotencyService() {
        cleanupExecutor.scheduleAtFixedRate(this::expireOldRecords, 1, 1, TimeUnit.MINUTES);
    }

    public PaymentOutcome processRequest(String key, PaymentRequest request) {
        IdempotencyRecord record = store.compute(key, (existingKey, existingRecord) -> {
            if (existingRecord == null) {
                return new IdempotencyRecord(request);
            }
            return existingRecord;
        });

        if (record.getFuture().isDone()) {
            if (!Objects.equals(record.getRequest(), request)) {
                throw new IllegalArgumentException("Idempotency key already used for a different request body.");
            }
            PaymentOutcome outcome = record.getFuture().join();
            return new PaymentOutcome(outcome.getResponse(), outcome.getStatus(), true);
        }

        if (!Objects.equals(record.getRequest(), request)) {
            throw new IllegalArgumentException("Idempotency key already used for a different request body.");
        }

        synchronized (record) {
            if (record.getFuture().isDone()) {
                PaymentOutcome outcome = record.getFuture().join();
                return new PaymentOutcome(outcome.getResponse(), outcome.getStatus(), true);
            }

            try {
                simulatePayment(request);
                PaymentResponse response = new PaymentResponse(String.format("Charged %d %s", request.getAmount(), request.getCurrency()));
                PaymentOutcome outcome = new PaymentOutcome(response, HttpStatus.CREATED, false);
                record.getFuture().complete(outcome);
                return outcome;
            } catch (RuntimeException ex) {
                record.getFuture().completeExceptionally(ex);
                throw ex;
            }
        }
    }

    private void simulatePayment(PaymentRequest request) {
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Payment processing interrupted.", e);
        }
    }

    private void expireOldRecords() {
        Instant cutoff = Instant.now().minus(RECORD_TTL);
        store.entrySet().removeIf(entry -> {
            IdempotencyRecord record = entry.getValue();
            return record.getFuture().isDone() && record.getCreatedAt().isBefore(cutoff);
        });
    }
}
