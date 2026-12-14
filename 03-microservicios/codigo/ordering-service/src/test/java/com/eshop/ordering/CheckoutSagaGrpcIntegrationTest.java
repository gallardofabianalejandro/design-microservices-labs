package com.eshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.eshop.ordering.domain.model.OrderStatus;
import com.eshop.ordering.domain.model.ShippingAddress;
import com.eshop.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.ordering.domain.port.out.StockClient;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Las mismas sagas que CheckoutSagaIntegrationTest, con app.clients.stock.transport=grpc contra un stock gRPC simulado. */
@SpringBootTest(properties = {"app.clients.stock.transport=grpc", "test.fake-stock=false"})
@Import({TestcontainersConfig.class, FakeCartConfig.class, FakeServicesConfig.class})
@ActiveProfiles("test")
class CheckoutSagaGrpcIntegrationTest {

    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");
    private static final FakeGrpcStockServer STOCK_SERVER = FakeGrpcStockServer.start();

    @Autowired CheckoutUseCase checkout;
    @Autowired GetOrderUseCase getOrder;
    @Autowired FakeCartConfig.FakeCarts carts;
    @Autowired FakeServicesConfig.FakePayments payments;
    @Autowired ApplicationContext context;

    private String user;

    @DynamicPropertySource
    static void stockAddress(DynamicPropertyRegistry registry) {
        registry.add("app.infra.grpc.client.channels.stock.address", STOCK_SERVER::address);
    }

    @AfterAll
    static void stopServer() {
        STOCK_SERVER.close();
    }

    @BeforeEach
    void newUser() {
        user = "g" + UUID.randomUUID().toString().substring(0, 8);
        STOCK_SERVER.reset();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null));
        carts.put(user, 1, 2);
    }

    private UUID place(String token) {
        return checkout.checkout(user, ADDRESS, token, UUID.randomUUID().toString()).order().id();
    }

    private OrderStatus statusOf(UUID id) {
        return getOrder.getOrder(user, id).status();
    }

    @Test
    void context_whenTransportIsGrpc_thenExactlyTheGrpcStockClientIsActive() {
        var clients = context.getBeansOfType(StockClient.class);

        assertThat(clients).hasSize(1);
        assertThat(clients.values().iterator().next().getClass().getSimpleName()).isEqualTo("StockGrpcAdapter");
    }

    @Test
    void checkout_whenStockAndPaymentSucceed_thenOrderIsConfirmedAndStockWasReservedAndCommittedOverGrpc() {
        var id = place("tok_visa");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.CONFIRMED));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(payments.callsFor(id)).containsExactly("charge", "capture"));

        assertThat(STOCK_SERVER.callsFor(id)).containsExactly("reserve", "commit");
        assertThat(STOCK_SERVER.metadata).allMatch(m -> m.contains("auth=true"));
    }

    @Test
    void checkout_whenOutOfStock_thenOrderIsRejectedWithReasonAndNothingWasCharged() {
        STOCK_SERVER.outOfStock = true;
        var id = place("tok_visa");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.REJECTED));

        assertThat(getOrder.getOrder(user, id).rejectionReason()).contains("Sin stock");
        assertThat(payments.callsFor(id)).isEmpty();
    }

    @Test
    void checkout_whenPaymentDeclined_thenOrderIsRejectedAndTheStockIsReleasedOverGrpc() {
        var id = place("tok_declined");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.REJECTED));

        assertThat(STOCK_SERVER.callsFor(id)).containsExactly("reserve", "release");
    }

    @Test
    void checkout_whenStockIsTemporarilyUnavailable_thenTheSagaRetriesAndTheOrderIsConfirmed() {
        STOCK_SERVER.failNextReserves.set(1);
        var id = place("tok_visa");

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(statusOf(id)).isEqualTo(OrderStatus.CONFIRMED));

        assertThat(STOCK_SERVER.callsFor(id).stream().filter("reserve"::equals).count()).isEqualTo(2);
    }
}
