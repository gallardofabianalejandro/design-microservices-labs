package com.eshop.ordering;

import com.eshop.ordering.domain.exception.OutOfStockException;
import com.eshop.ordering.domain.exception.PaymentDeclinedException;
import com.eshop.ordering.domain.model.StockLine;
import com.eshop.ordering.domain.port.out.PaymentClient;
import com.eshop.ordering.domain.port.out.StockClient;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Inventario y cobros en memoria: dejan constancia de cada llamada y permiten simular rechazos y caidas. */
@TestConfiguration
public class FakeServicesConfig {

    public static final class FakeStock implements StockClient {
        public final List<String> calls = new CopyOnWriteArrayList<>();
        public volatile boolean outOfStock;
        public final AtomicInteger failNextReserves = new AtomicInteger();

        @Override
        public void reserve(UUID orderId, List<StockLine> lines, String idempotencyKey) {
            calls.add("reserve:" + orderId);
            if (failNextReserves.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
                throw new IllegalStateException("stock caido");
            }
            if (outOfStock) {
                throw new OutOfStockException("Sin stock suficiente para el pedido");
            }
        }

        @Override
        public void release(UUID orderId) {
            calls.add("release:" + orderId);
        }

        @Override
        public void commit(UUID orderId) {
            calls.add("commit:" + orderId);
        }

        public List<String> callsFor(UUID orderId) {
            return calls.stream().filter(c -> c.endsWith(orderId.toString())).map(c -> c.split(":")[0]).toList();
        }
    }

    public static final class FakePayments implements PaymentClient {
        public final List<String> calls = new CopyOnWriteArrayList<>();

        @Override
        public void charge(UUID orderId, BigDecimal amount, String currency, String paymentToken, String idempotencyKey) {
            calls.add("charge:" + orderId);
            if ("tok_declined".equals(paymentToken)) {
                throw new PaymentDeclinedException("Pago rechazado");
            }
        }

        @Override
        public void refund(UUID orderId) {
            calls.add("refund:" + orderId);
        }

        @Override
        public void capture(UUID orderId) {
            calls.add("capture:" + orderId);
        }

        public List<String> callsFor(UUID orderId) {
            return calls.stream().filter(c -> c.endsWith(orderId.toString())).map(c -> c.split(":")[0]).toList();
        }
    }

    /** test.fake-stock=false deja el StockClient real (por ejemplo el gRPC contra FakeGrpcStockServer). */
    @Bean
    @Primary
    @ConditionalOnProperty(name = "test.fake-stock", havingValue = "true", matchIfMissing = true)
    FakeStock fakeStock() {
        return new FakeStock();
    }

    @Bean
    @Primary
    FakePayments fakePayments() {
        return new FakePayments();
    }
}
