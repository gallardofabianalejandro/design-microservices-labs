package com.eshop.ordering.infrastructure.saga;

import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.exception.PaymentDeclinedException;
import com.eshop.ordering.domain.port.in.OrderLifecycleUseCase;
import com.eshop.ordering.domain.port.out.PaymentClient;
import com.eshop.ordering.domain.port.out.StockClient;
import com.nacionservicios.emv.saga.SagaDefinition;
import com.nacionservicios.emv.saga.SagaStepFailedException;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Checkout: reservar stock y cobrar son compensables (liberar, reembolsar); confirmar el pedido es el pivote; confirmar
 * el stock y capturar el cobro vienen despues y solo se reintentan. Sin stock o con tarjeta rechazada la saga compensa.
 */
@Configuration
class CheckoutSagaConfig {

    static final String TYPE = "checkout";
    private static final String CURRENCY = "USD";

    @Bean
    SagaDefinition<CheckoutData> checkoutSaga(StockClient stock, PaymentClient payments, OrderLifecycleUseCase orders) {
        return SagaDefinition.named(TYPE, CheckoutData.class)
                .step("open-order", c -> c.data(), c -> orders.reject(c.data().orderId(), c.failure()))
                .step("reserve-stock", c -> {
                    business(() -> {
                        stock.reserve(c.data().orderId(), c.data().lines(), c.idempotencyKey());
                        return null;
                    });
                    return c.data();
                }, c -> stock.release(c.data().orderId()))
                .step("charge-payment", c -> {
                    business(() -> {
                        payments.charge(c.data().orderId(), c.data().total(), CURRENCY, c.data().paymentToken(),
                                c.idempotencyKey());
                        return null;
                    });
                    return c.data();
                }, c -> payments.refund(c.data().orderId()))
                .pivot("confirm-order", c -> {
                    orders.confirm(c.data().orderId(), c.data().cartVersion());
                    return c.data();
                })
                .retryable("commit-stock", c -> {
                    stock.commit(c.data().orderId());
                    return c.data();
                })
                .retryable("capture-payment", c -> {
                    payments.capture(c.data().orderId());
                    return c.data();
                })
                .build();
    }

    private static void business(Supplier<Void> call) {
        try {
            call.get();
        } catch (OutOfStockException | PaymentDeclinedException e) {
            throw new SagaStepFailedException(e.getMessage(), e);
        }
    }
}
