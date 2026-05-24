package com.igirepay.idempotency.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public class PaymentRequest {
    private final long amount;
    private final String currency;

    @JsonCreator
    public PaymentRequest(
            @JsonProperty("amount") long amount,
            @JsonProperty("currency") String currency
    ) {
        this.amount = amount;
        this.currency = currency == null ? "" : currency.trim();
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PaymentRequest)) return false;
        PaymentRequest that = (PaymentRequest) o;
        return amount == that.amount && Objects.equals(currency, that.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount, currency);
    }
}
