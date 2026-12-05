package com.ngogia.eshop.payment.gateway;

public final class PaymentProviderRejectedException extends PaymentProviderException {
    PaymentProviderRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
