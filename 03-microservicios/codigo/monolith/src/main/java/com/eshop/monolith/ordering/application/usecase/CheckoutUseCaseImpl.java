package com.eshop.monolith.ordering.application.usecase;

import com.eshop.monolith.ordering.domain.exception.CartChangedException;
import com.eshop.monolith.ordering.domain.exception.CartUnavailableException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.ordering.domain.exception.OrderNotFoundException;
import com.eshop.monolith.ordering.domain.model.CartSnapshot;
import com.eshop.monolith.ordering.domain.model.CheckoutResult;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.OrderLine;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.monolith.ordering.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.ordering.domain.port.out.CartClient;
import com.eshop.monolith.ordering.domain.port.out.IdempotencyGuard;
import com.eshop.monolith.ordering.domain.port.out.OrderRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Checkout idempotente con el carrito en otro servicio. Orden: leer el carrito (sin estado), en una transaccion tomar la
 * clave + guardar el pedido + completar la clave, y recien despues vaciar el carrito con la version leida. Si el vaciado
 * falla el pedido ya existe; reintentar con la misma clave devuelve ese pedido y vuelve a intentar vaciar.
 */
@Service
public class CheckoutUseCaseImpl implements CheckoutUseCase, ListOrdersUseCase, GetOrderUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(CheckoutUseCaseImpl.class);

    private final CartClient carts;
    private final OrderRepository orders;
    private final IdempotencyGuard idempotency;
    private final TransactionOperations tx;

    public CheckoutUseCaseImpl(CartClient carts, OrderRepository orders, IdempotencyGuard idempotency, TransactionOperations tx) {
        this.carts = carts;
        this.orders = orders;
        this.idempotency = idempotency;
        this.tx = tx;
    }

    @Override
    public CheckoutResult checkout(String userName, ShippingAddress address, String idempotencyKey) {
        var requestHash = fingerprint(address);
        var existing = tx.execute(status -> orders.findByIdempotencyKey(userName, idempotencyKey).orElse(null));
        if (existing != null) {
            return replayed(existing.order(), existing.requestHash(), requestHash, idempotencyKey);
        }
        var cart = carts.current();
        var scopedKey = userName + ":checkout:" + idempotencyKey;
        var result = tx.execute(status -> {
            if (!idempotency.tryAcquire(scopedKey)) {
                var raced = orders.findByIdempotencyKey(userName, idempotencyKey)
                        .orElseThrow(() -> new IdempotencyKeyInProgressException(idempotencyKey));
                return replayResult(raced.order(), raced.requestHash(), requestHash, idempotencyKey);
            }
            var order = orders.save(Order.place(userName, cart, address), idempotencyKey, requestHash);
            idempotency.complete(scopedKey);
            return new CheckoutResult(order, false);
        });
        if (!result.replayed()) {
            clearAfterOrder(cart);
        }
        return result;
    }

    private CheckoutResult replayed(Order order, String storedHash, String requestHash, String idempotencyKey) {
        var result = replayResult(order, storedHash, requestHash, idempotencyKey);
        clearIfStillTheSame(order);
        return result;
    }

    private static CheckoutResult replayResult(Order order, String storedHash, String requestHash, String idempotencyKey) {
        if (!storedHash.equals(requestHash)) {
            throw new IdempotencyKeyReusedException(idempotencyKey);
        }
        return new CheckoutResult(order, true);
    }

    /** El pedido ya esta guardado: si el carrito no se puede vaciar ahora, no se deshace nada. */
    private void clearAfterOrder(CartSnapshot cart) {
        try {
            carts.clear(cart.version());
        } catch (CartUnavailableException | CartChangedException e) {
            LOG.warn("Pedido creado pero el carrito no se vacio: {}", e.getMessage());
        }
    }

    /** Reintento con la misma clave: vacia solo si el carrito sigue con exactamente las lineas del pedido. */
    private void clearIfStillTheSame(Order order) {
        try {
            var cart = carts.current();
            if (sameLines(cart.lines(), order.items())) {
                carts.clear(cart.version());
            }
        } catch (CartUnavailableException | CartChangedException e) {
            LOG.warn("Reintento de checkout: el carrito sigue sin vaciarse: {}", e.getMessage());
        }
    }

    private static boolean sameLines(List<OrderLine> cart, List<OrderLine> ordered) {
        return !cart.isEmpty() && cart.equals(ordered);
    }

    @Override
    @Transactional(readOnly = true)
    public Paged<Order> listOrders(String userName, int page, int size) {
        return orders.findByUserName(userName, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Order getOrder(String userName, UUID orderId) {
        return orders.findByIdAndUserName(orderId, userName).orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    /** Huella de la direccion con cada campo precedido por su largo, para que dos direcciones distintas no coincidan. */
    private static String fingerprint(ShippingAddress address) {
        var canonical = Stream.of(address.firstName(), address.lastName(), address.emailAddress(), address.addressLine())
                .map(field -> field.length() + ":" + field)
                .collect(Collectors.joining("|"));
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
