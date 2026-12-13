package com.eshop.ordering.infrastructure.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Donde estan los cobros (app.ordering.payment.url). */
@ConfigurationProperties(prefix = "app.ordering.payment")
public record PaymentClientProperties(String url) {
}
