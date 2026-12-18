package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.ordering.domain.model.OrderStatus;
import com.eshop.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.ordering.domain.model.ShippingAddress;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/** El checkout de punta a punta dentro del servicio: base real, saga real en segundo plano, stock y cobros simulados. */
@SpringBootTest
@Import({TestcontainersConfig.class, FakeCartConfig.class, FakeServicesConfig.class})
@ActiveProfiles("test")
class CheckoutSagaIntegrationTest {

    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    @Autowired CheckoutUseCase checkout;
    @Autowired GetOrderUseCase getOrder;
    @Autowired FakeCartConfig.FakeCarts carts;
    @Autowired FakeServicesConfig.FakeStock stock;
    @Autowired FakeServicesConfig.FakePayments payments;
    @Autowired JdbcTemplate jdbc;
    @Autowired io.micrometer.core.instrument.MeterRegistry meters;

    private String user;

    @BeforeEach
    void newUser() {
        user = "u" + UUID.randomUUID().toString().substring(0, 8);
        stock.outOfStock = false;
        stock.failNextReserves.set(0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null));
        carts.put(user, 1, 2);
    }

    private UUID place(String token) {
        return checkout.checkout(user, ADDRESS, token, UUID.randomUUID().toString()).order().id();
    }

    private OrderStatus statusOf(UUID id) {
        return getOrder.getOrder(user, id).status();
    }

    private int placedEvents(UUID id) {
        return jdbc.queryForObject("select count(*) from outbox_events where event_type = 'com.eshop.ordering.order.placed.v1' and payload like ?",
                Integer.class, "%" + id + "%");
    }

    @Test
    void checkout_whenStockAndPaymentSucceed_thenOrderIsConfirmedWithOneEventAndTheFullStepSequence() {
        var id = place("tok_visa");
        assertThat(statusOf(id)).as("nace PENDING").isEqualTo(OrderStatus.PENDING);

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.CONFIRMED));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(payments.callsFor(id)).containsExactly("charge", "capture"));

        assertThat(stock.callsFor(id)).containsExactly("reserve", "commit");
        assertThat(placedEvents(id)).isEqualTo(1);
    }

    @Test
    void checkout_whenTheSagaRuns_thenItsStepsAndStatesAreMeasured() {
        var id = place("tok_visa");
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.CONFIRMED));

        assertThat(meters.find("saga.step").tag("kind", "EXECUTE").tag("outcome", "OK").timers())
                .as("un timer por paso ejecutado").isNotEmpty();
        assertThat(meters.find("saga.instances").tag("status", "FAILED").gauge())
                .as("el gauge de sagas atascadas, para alertar").isNotNull();
        assertThat(meters.find("saga.instances").tag("status", "FAILED").gauge().value()).isZero();
    }

    @Test
    void checkout_whenOutOfStock_thenOrderIsRejectedWithReasonAndNothingWasCharged() {
        stock.outOfStock = true;
        var id = place("tok_visa");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.REJECTED));

        assertThat(getOrder.getOrder(user, id).rejectionReason()).contains("Sin stock");
        assertThat(payments.callsFor(id)).isEmpty();
        assertThat(placedEvents(id)).isZero();
    }

    @Test
    void checkout_whenPaymentDeclined_thenOrderIsRejectedAndTheStockIsReleased() {
        var id = place("tok_declined");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.REJECTED));

        assertThat(getOrder.getOrder(user, id).rejectionReason()).contains("Pago rechazado");
        assertThat(stock.callsFor(id)).containsExactly("reserve", "release");
        assertThat(payments.callsFor(id)).containsExactly("charge");
        assertThat(placedEvents(id)).isZero();
    }

    @Test
    void checkout_whenStockIsTemporarilyDown_thenTheSagaRetriesAndTheOrderIsConfirmed() {
        stock.failNextReserves.set(1);
        var id = place("tok_visa");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.CONFIRMED));

        assertThat(stock.callsFor(id).stream().filter("reserve"::equals).count()).isEqualTo(2);
    }
}
