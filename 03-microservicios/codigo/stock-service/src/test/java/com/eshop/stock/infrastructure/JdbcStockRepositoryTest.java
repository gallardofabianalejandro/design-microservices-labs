package com.eshop.stock.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.ReservationRequest;
import com.eshop.stock.domain.model.ReservationStatus;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.port.out.StockRepository;
import com.eshop.stock.TestcontainersConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionOperations;

/** Contra Postgres real: el descuento atomico, la idempotencia y las carreras. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class JdbcStockRepositoryTest {

    private static long nextProduct = 5000;

    private final StockRepository repository;
    private final JdbcTemplate jdbc;
    private final TransactionOperations tx;

    @Autowired
    JdbcStockRepositoryTest(StockRepository repository, JdbcTemplate jdbc, TransactionOperations tx) {
        this.repository = repository;
        this.jdbc = jdbc;
        this.tx = tx;
    }

    private static synchronized long newProduct() {
        return nextProduct++;
    }

    private long product(int stock) {
        var id = newProduct();
        tx.executeWithoutResult(status -> jdbc.update("insert into stock.stock_items (product_id, available) values (?, ?)", id, stock));
        return id;
    }

    private int available(long productId) {
        return repository.findStock(productId).orElseThrow().available();
    }

    private static ReservationRequest request(UUID order, String key, ReservationLine... lines) {
        return new ReservationRequest(order, key, List.of(lines));
    }

    private ReserveOutcome reserve(ReservationRequest request) {
        return repository.reserve(Reservation.reserved(request));
    }

    @Test
    void seed_whenMigrated_thenProductsOneToNineHaveHundred() {
        for (long id = 1; id <= 9; id++) {
            assertThat(repository.findStock(id)).isPresent();
        }
        assertThat(repository.findStock(10_000_000L)).isEmpty();
    }

    @Test
    void reserve_whenEnoughStock_thenCreatedAndDecremented() {
        var p = product(10);

        var outcome = reserve(request(UUID.randomUUID(), UUID.randomUUID().toString(), new ReservationLine(p, 4)));

        assertThat(outcome).isInstanceOf(ReserveOutcome.Created.class);
        assertThat(available(p)).isEqualTo(6);
    }

    @Test
    void reserve_whenOneLineLacksStock_thenNothingIsDiscounted() {
        var plenty = product(10);
        var scarce = product(1);
        var order = UUID.randomUUID();

        assertThatThrownBy(() -> reserve(request(order, "k-" + order, new ReservationLine(plenty, 5), new ReservationLine(scarce, 2))))
                .isInstanceOf(OutOfStockException.class)
                .hasMessageContaining(String.valueOf(scarce));

        assertThat(available(plenty)).isEqualTo(10);
        assertThat(available(scarce)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from stock.reservations where order_id = ?", Integer.class, order)).isZero();
    }

    @Test
    void reserve_whenProductHasNoStockRow_thenOutOfStock() {
        var order = UUID.randomUUID();

        assertThatThrownBy(() -> reserve(request(order, "k-" + order, new ReservationLine(9_999_999L, 1))))
                .isInstanceOf(OutOfStockException.class);
    }

    @Test
    void reserve_whenSameKeyAgain_thenReplayedWithoutDiscountingTwice() {
        var p = product(10);
        var order = UUID.randomUUID();
        var request = request(order, "k-" + order, new ReservationLine(p, 3));

        var first = reserve(request);
        var second = reserve(request);

        assertThat(first).isInstanceOf(ReserveOutcome.Created.class);
        assertThat(second).isInstanceOf(ReserveOutcome.Replayed.class);
        assertThat(second.reservation().id()).isEqualTo(first.reservation().id());
        assertThat(second.reservation().lines()).containsExactly(new ReservationLine(p, 3));
        assertThat(available(p)).isEqualTo(7);
    }

    @Test
    void reserve_whenSameOrderWithAnotherKey_thenReplayedWithTheStoredReservation() {
        var p = product(10);
        var order = UUID.randomUUID();
        var first = reserve(request(order, "a-" + order, new ReservationLine(p, 3)));

        var second = reserve(request(order, "b-" + order, new ReservationLine(p, 3)));

        assertThat(second).isInstanceOf(ReserveOutcome.Replayed.class);
        assertThat(second.reservation().idempotencyKey()).isEqualTo("a-" + order);
        assertThat(second.reservation().id()).isEqualTo(first.reservation().id());
        assertThat(available(p)).isEqualTo(7);
    }

    @Test
    void release_whenReserved_thenStockReturnsOnlyOnce() {
        var p = product(10);
        var order = UUID.randomUUID();
        reserve(request(order, "k-" + order, new ReservationLine(p, 4)));

        repository.release(order);
        repository.release(order);

        assertThat(available(p)).isEqualTo(10);
        var again = reserve(request(order, "k-" + order, new ReservationLine(p, 4)));
        assertThat(again.reservation().status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(available(p)).as("una reserva liberada no se vuelve a reservar").isEqualTo(10);
    }

    @Test
    void release_whenUnknownOrder_thenNoEffect() {
        repository.release(UUID.randomUUID());
    }

    @Test
    void commit_whenReserved_thenStockStaysDiscountedAndReleaseDoesNothing() {
        var p = product(10);
        var order = UUID.randomUUID();
        reserve(request(order, "k-" + order, new ReservationLine(p, 4)));

        repository.commit(order);
        repository.commit(order);
        repository.release(order);

        assertThat(available(p)).isEqualTo(6);
        assertThat(reserve(request(order, "k-" + order, new ReservationLine(p, 4))).reservation().status())
                .isEqualTo(ReservationStatus.COMMITTED);
    }

    @Test
    void commit_whenAlreadyReleased_thenStaysReleased() {
        var p = product(10);
        var order = UUID.randomUUID();
        reserve(request(order, "k-" + order, new ReservationLine(p, 4)));
        repository.release(order);

        repository.commit(order);

        assertThat(reserve(request(order, "k-" + order, new ReservationLine(p, 4))).reservation().status())
                .isEqualTo(ReservationStatus.RELEASED);
        assertThat(available(p)).isEqualTo(10);
    }

    @Test
    void reserve_whenManyThreadsRace_thenStockNeverGoesNegative() throws Exception {
        var p = product(50);
        var outcomes = race(100, i -> {
            var order = UUID.randomUUID();
            return () -> reserve(request(order, "k-" + order, new ReservationLine(p, 1)));
        });

        assertThat(outcomes.created()).isEqualTo(50);
        assertThat(outcomes.outOfStock()).isEqualTo(50);
        assertThat(available(p)).isZero();
    }

    @Test
    void reserve_whenMultiLineOrdersRace_thenAllOrNothingAndNoNegativeStock() throws Exception {
        var plenty = product(10);
        var scarce = product(3);
        var outcomes = race(20, i -> {
            var order = UUID.randomUUID();
            return () -> reserve(request(order, "k-" + order, new ReservationLine(plenty, 1), new ReservationLine(scarce, 1)));
        });

        assertThat(outcomes.created()).isEqualTo(3);
        assertThat(available(scarce)).isZero();
        assertThat(available(plenty)).isEqualTo(7);
    }

    @Test
    void reserve_whenSameKeyRacesFromManyThreads_thenOneReservationAndOneDiscount() throws Exception {
        var p = product(10);
        var order = UUID.randomUUID();
        var request = request(order, "k-" + order, new ReservationLine(p, 2));

        var outcomes = race(20, i -> () -> reserve(request));

        assertThat(outcomes.created()).isEqualTo(1);
        assertThat(outcomes.replayed()).isEqualTo(19);
        assertThat(available(p)).isEqualTo(8);
    }

    private record Outcomes(int created, int replayed, int outOfStock) { }

    private interface Task {
        Callable<ReserveOutcome> create(int index);
    }

    private static Outcomes race(int threads, Task task) throws Exception {
        var ready = new CountDownLatch(threads);
        var go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(threads)) {
            var futures = new ArrayList<java.util.concurrent.Future<Object>>();
            for (int i = 0; i < threads; i++) {
                var call = task.create(i);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return call.call();
                    } catch (OutOfStockException e) {
                        return e;
                    }
                }));
            }
            ready.await();
            go.countDown();
            int created = 0;
            int replayed = 0;
            int out = 0;
            for (var future : futures) {
                switch (future.get()) {
                    case ReserveOutcome.Created c -> created++;
                    case ReserveOutcome.Replayed r -> replayed++;
                    case OutOfStockException e -> out++;
                    default -> throw new IllegalStateException("resultado inesperado");
                }
            }
            return new Outcomes(created, replayed, out);
        }
    }
}
