package com.eshop.payment.domain.model;

/** Resultado de crear un cobro y si es la repeticion de uno ya registrado. */
public record PaymentOutcome(Payment payment, boolean replayed) {}
