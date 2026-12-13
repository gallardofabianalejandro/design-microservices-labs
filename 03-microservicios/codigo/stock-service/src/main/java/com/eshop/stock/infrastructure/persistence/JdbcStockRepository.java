package com.eshop.stock.infrastructure.persistence;

import com.eshop.stock.domain.exception.OutOfStockException;
import com.eshop.stock.domain.model.Reservation;
import com.eshop.stock.domain.model.ReservationLine;
import com.eshop.stock.domain.model.ReservationStatus;
import com.eshop.stock.domain.model.ReserveOutcome;
import com.eshop.stock.domain.model.StockLevel;
import com.eshop.stock.domain.port.out.StockRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock en SQL directo: cada cambio es un UPDATE condicional (sin leer y despues escribir), asi que dos replicas no
 * pueden dejar el stock negativo ni duplicar una reserva. Las lineas se recorren siempre por producto para no
 * generar deadlocks entre reservas y liberaciones.
 */
@Repository
public class JdbcStockRepository implements StockRepository {

    private final JdbcClient jdbc;

    public JdbcStockRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public ReserveOutcome reserve(Reservation candidate) {
        var claimed = jdbc.sql("""
                INSERT INTO stock.reservations (id, order_id, idempotency_key, request_hash, status)
                VALUES (:id, :orderId, :key, :hash, 'RESERVED')
                ON CONFLICT DO NOTHING
                """)
                .param("id", candidate.id())
                .param("orderId", candidate.orderId())
                .param("key", candidate.idempotencyKey())
                .param("hash", candidate.requestHash())
                .update();
        if (claimed == 0) {
            return new ReserveOutcome.Replayed(existing(candidate));
        }
        for (var line : candidate.lines()) {
            var updated = jdbc.sql("""
                    UPDATE stock.stock_items SET available = available - :quantity, updated_at = now()
                    WHERE product_id = :productId AND available >= :quantity
                    """)
                    .param("quantity", line.quantity())
                    .param("productId", line.productId())
                    .update();
            if (updated == 0) {
                throw new OutOfStockException(line.productId());
            }
            jdbc.sql("INSERT INTO stock.reservation_lines (reservation_id, product_id, quantity) VALUES (:id, :productId, :quantity)")
                    .param("id", candidate.id())
                    .param("productId", line.productId())
                    .param("quantity", line.quantity())
                    .update();
        }
        return new ReserveOutcome.Created(candidate);
    }

    @Override
    @Transactional
    public void release(UUID orderId) {
        var released = jdbc.sql("""
                UPDATE stock.reservations SET status = 'RELEASED', updated_at = now()
                WHERE order_id = :orderId AND status = 'RESERVED'
                RETURNING id
                """)
                .param("orderId", orderId)
                .query(UUID.class)
                .optional();
        released.ifPresent(id -> lines(id).stream()
                .sorted(Comparator.comparingLong(ReservationLine::productId))
                .forEach(line -> jdbc.sql("UPDATE stock.stock_items SET available = available + :quantity, updated_at = now() WHERE product_id = :productId")
                        .param("quantity", line.quantity())
                        .param("productId", line.productId())
                        .update()));
    }

    @Override
    @Transactional
    public void commit(UUID orderId) {
        jdbc.sql("UPDATE stock.reservations SET status = 'COMMITTED', updated_at = now() WHERE order_id = :orderId AND status = 'RESERVED'")
                .param("orderId", orderId)
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StockLevel> findStock(long productId) {
        return jdbc.sql("SELECT product_id, available FROM stock.stock_items WHERE product_id = :productId")
                .param("productId", productId)
                .query((rs, row) -> new StockLevel(rs.getLong("product_id"), rs.getInt("available")))
                .optional();
    }

    private Reservation existing(Reservation candidate) {
        return byKey(candidate.idempotencyKey())
                .or(() -> byOrder(candidate.orderId()))
                .orElseThrow(() -> new IllegalStateException("La reserva en conflicto ya no existe"));
    }

    private Optional<Reservation> byKey(String key) {
        return jdbc.sql("SELECT id, order_id, idempotency_key, request_hash, status FROM stock.reservations WHERE idempotency_key = :key")
                .param("key", key)
                .query(this::map)
                .optional();
    }

    private Optional<Reservation> byOrder(UUID orderId) {
        return jdbc.sql("SELECT id, order_id, idempotency_key, request_hash, status FROM stock.reservations WHERE order_id = :orderId")
                .param("orderId", orderId)
                .query(this::map)
                .optional();
    }

    private Reservation map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        var id = rs.getObject("id", UUID.class);
        return new Reservation(id, rs.getObject("order_id", UUID.class), ReservationStatus.valueOf(rs.getString("status")),
                lines(id), rs.getString("idempotency_key"), rs.getString("request_hash"));
    }

    private List<ReservationLine> lines(UUID reservationId) {
        return jdbc.sql("SELECT product_id, quantity FROM stock.reservation_lines WHERE reservation_id = :id ORDER BY product_id")
                .param("id", reservationId)
                .query((rs, row) -> new ReservationLine(rs.getLong("product_id"), rs.getInt("quantity")))
                .list();
    }
}
