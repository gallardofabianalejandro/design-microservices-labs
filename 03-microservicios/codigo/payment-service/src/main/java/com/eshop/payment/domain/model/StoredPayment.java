package com.eshop.payment.domain.model;

/** Cobro junto con la huella de la solicitud que lo creo. */
public record StoredPayment(Payment payment, String requestHash) {}
