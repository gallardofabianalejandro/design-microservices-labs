package com.eshop.ordering.application.usecase;

import com.eshop.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.ordering.domain.exception.OrderNotFoundException;
import com.eshop.ordering.domain.model.CartSnapshot;
import com.eshop.ordering.domain.model.CheckoutResult;
import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.ShippingAddress;
import com.eshop.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.ordering.domain.port.in.ListOrdersUseCase;
import com.eshop.ordering.domain.port.out.CartClient;
import com.eshop.ordering.domain.port.out.IdempotencyGuard;
import com.eshop.ordering.domain.port.out.OrderProcess;
import com.eshop.ordering.domain.port.out.OrderRepository;
import com.eshop.ordering.domain.model.Paged;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Checkout idempotente con el carrito en otro servicio. Se lee el carrito (sin estado) y, en una transaccion, se toma la
 * clave, se guarda el pedido PENDING y se arranca su saga; el cobro y el stock los resuelve la saga, no esta llamada.
 */
@Service
public class CheckoutUseCaseImpl implements CheckoutUseCase, ListOrdersUseCase, GetOrderUseCase {

    private final CartClient carts;
    private final OrderRepository orders;
    private final OrderProcess process;
    private final IdempotencyGuard idempotency;
    private final TransactionOperations tx;

    public CheckoutUseCaseImpl(CartClient carts, OrderRepository orders, OrderProcess process, IdempotencyGuard idempotency, TransactionOperations tx) {
        this.carts = carts;
        this.orders = orders;
        this.process = process;
        this.idempotency = idempotency;
        this.tx = tx;
    }

    @Override
    public CheckoutResult checkout(String userName, ShippingAddress address, String paymentToken, String idempotencyKey) {
        var requestHash = fingerprint(address, paymentToken);
        var existing = tx.execute(status -> orders.findByIdempotencyKey(userName, idempotencyKey).orElse(null));
        if (existing != null) {
            return replayResult(existing.order(), existing.requestHash(), requestHash, idempotencyKey);
        }
        var cart = carts.current();
        var scopedKey = userName + ":checkout:" + idempotencyKey;
        return tx.execute(status -> {
            if (!idempotency.tryAcquire(scopedKey)) {
                var raced = orders.findByIdempotencyKey(userName, idempotencyKey)
                        .orElseThrow(() -> new IdempotencyKeyInProgressException(idempotencyKey));
                return replayResult(raced.order(), raced.requestHash(), requestHash, idempotencyKey);
            }
            var order = orders.save(Order.place(userName, cart, address), idempotencyKey, requestHash);
            process.start(order, paymentToken, cart.version());
            idempotency.complete(scopedKey);
            return new CheckoutResult(order, false);
        });
    }

    private static CheckoutResult replayResult(Order order, String storedHash, String requestHash, String idempotencyKey) {
        if (!storedHash.equals(requestHash)) {
            throw new IdempotencyKeyReusedException(idempotencyKey);
        }
        return new CheckoutResult(order, true);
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

    /** Huella de la solicitud (direccion y medio de pago) con cada campo precedido por su largo, para que dos direcciones distintas no coincidan. */
    private static String fingerprint(ShippingAddress address, String paymentToken) {
        var canonical = Stream.of(address.firstName(), address.lastName(), address.emailAddress(), address.addressLine(), paymentToken)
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
