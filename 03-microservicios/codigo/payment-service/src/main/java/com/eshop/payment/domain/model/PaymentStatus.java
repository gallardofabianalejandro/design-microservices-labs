package com.eshop.payment.domain.model;

/** Ciclo de vida de un cobro: DECLINED, CAPTURED y REFUNDED son terminales salvo AUTHORIZED. */
public enum PaymentStatus {
    AUTHORIZED,
    DECLINED,
    CAPTURED,
    REFUNDED
}
