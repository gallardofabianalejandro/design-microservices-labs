package com.eshop.monolith.ordering.application.usecase;

import com.eshop.monolith.basket.domain.port.in.ClearCartUseCase;
import com.eshop.monolith.basket.domain.port.in.GetCartUseCase;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyInProgressException;
import com.eshop.monolith.ordering.domain.exception.IdempotencyKeyReusedException;
import com.eshop.monolith.ordering.domain.exception.OrderNotFoundException;
import com.eshop.monolith.ordering.domain.model.CheckoutResult;
import com.eshop.monolith.ordering.domain.model.Order;
import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import com.eshop.monolith.ordering.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.ordering.domain.port.in.GetOrderUseCase;
import com.eshop.monolith.ordering.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.ordering.domain.port.out.IdempotencyGuard;
import com.eshop.monolith.ordering.domain.port.out.OrderRepository;
import com.eshop.monolith.shared.domain.model.Paged;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checkout idempotente. La clave, el pedido y el borrado del carrito se confirman en la misma transaccion: si algo falla
 * o el proceso se corta, no queda una clave tomada sin pedido, y el reintento con la misma clave devuelve el pedido.
 */
@Service
public class CheckoutUseCaseImpl implements CheckoutUseCase, ListOrdersUseCase, GetOrderUseCase {

    private final GetCartUseCase getCart;
    private final ClearCartUseCase clearCart;
    private final OrderRepository orders;
    private final IdempotencyGuard idempotency;

    public CheckoutUseCaseImpl(GetCartUseCase getCart, ClearCartUseCase clearCart, OrderRepository orders, IdempotencyGuard idempotency) {
        this.getCart = getCart;
        this.clearCart = clearCart;
        this.orders = orders;
        this.idempotency = idempotency;
    }

    @Override
    @Transactional
    public CheckoutResult checkout(String userName, ShippingAddress address, String idempotencyKey) {
        var scopedKey = userName + ":checkout:" + idempotencyKey;
        var requestHash = fingerprint(address);
        if (!idempotency.tryAcquire(scopedKey)) {
            return replay(userName, idempotencyKey, requestHash);
        }
        var cart = getCart.getCart(userName);
        var order = orders.save(Order.place(cart, address), idempotencyKey, requestHash);
        clearCart.clearCart(userName);
        idempotency.complete(scopedKey);
        return new CheckoutResult(order, false);
    }

    private CheckoutResult replay(String userName, String idempotencyKey, String requestHash) {
        var existing = orders.findByIdempotencyKey(userName, idempotencyKey)
                .orElseThrow(() -> new IdempotencyKeyInProgressException(idempotencyKey));
        if (!existing.requestHash().equals(requestHash)) {
            throw new IdempotencyKeyReusedException(idempotencyKey);
        }
        return new CheckoutResult(existing.order(), true);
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
