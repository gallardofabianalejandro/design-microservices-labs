package com.eshop.payment.application.usecase;

import com.eshop.payment.domain.exception.IdempotencyKeyReusedException;
import com.eshop.payment.domain.exception.PaymentDeclinedException;
import com.eshop.payment.domain.exception.PaymentNotFoundException;
import com.eshop.payment.domain.model.GatewayResult;
import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.PaymentOutcome;
import com.eshop.payment.domain.model.PaymentRequest;
import com.eshop.payment.domain.model.PaymentStatus;
import com.eshop.payment.domain.port.in.CapturePaymentUseCase;
import com.eshop.payment.domain.port.in.CreatePaymentUseCase;
import com.eshop.payment.domain.port.in.GetPaymentUseCase;
import com.eshop.payment.domain.port.in.RefundPaymentUseCase;
import com.eshop.payment.domain.port.out.PaymentGateway;
import com.eshop.payment.domain.port.out.PaymentLock;
import com.eshop.payment.domain.port.out.PaymentRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Cobros idempotentes. Crear toma un lock por clave y pedido dentro de la transaccion, busca un cobro previo y recien
 * entonces llama al proveedor, de modo que dos pedidos simultaneos producen un solo cobro. El rechazo se registra antes
 * de avisarlo, asi un reintento no vuelve al proveedor.
 */
@Service
public class PaymentUseCaseImpl implements CreatePaymentUseCase, CapturePaymentUseCase, RefundPaymentUseCase, GetPaymentUseCase {

    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final PaymentLock lock;
    private final TransactionOperations tx;
    private final Clock clock;

    public PaymentUseCaseImpl(PaymentRepository payments, PaymentGateway gateway, PaymentLock lock, TransactionOperations tx, Clock clock) {
        this.payments = payments;
        this.gateway = gateway;
        this.lock = lock;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public PaymentOutcome create(String idempotencyKey, PaymentRequest request) {
        var outcome = tx.execute(status -> createOrReplay(idempotencyKey, request));
        if (outcome.payment().status() == PaymentStatus.DECLINED) {
            throw new PaymentDeclinedException(request.orderId());
        }
        return outcome;
    }

    private PaymentOutcome createOrReplay(String idempotencyKey, PaymentRequest request) {
        lock.acquire(idempotencyKey, request.orderId());
        var hash = request.fingerprint();
        var byKey = payments.findByIdempotencyKey(idempotencyKey);
        if (byKey.isPresent()) {
            if (!byKey.get().requestHash().equals(hash)) {
                throw new IdempotencyKeyReusedException(idempotencyKey);
            }
            return new PaymentOutcome(byKey.get().payment(), true);
        }
        var byOrder = payments.findByOrderId(request.orderId());
        if (byOrder.isPresent()) {
            return new PaymentOutcome(byOrder.get(), true);
        }
        var now = clock.instant();
        var payment = switch (gateway.charge(request)) {
            case GatewayResult.Approved approved -> Payment.authorized(request, now);
            case GatewayResult.Declined declined -> Payment.declined(request, now);
        };
        return new PaymentOutcome(payments.save(payment, idempotencyKey, hash), false);
    }

    @Override
    public void capture(UUID orderId) {
        tx.executeWithoutResult(status -> {
            var current = payments.findByOrderIdForUpdate(orderId).orElseThrow(() -> new PaymentNotFoundException(orderId));
            var captured = current.capture();
            if (captured.status() != current.status()) {
                payments.updateStatus(captured);
            }
        });
    }

    @Override
    public void refund(UUID orderId) {
        tx.executeWithoutResult(status -> payments.findByOrderIdForUpdate(orderId).ifPresent(current -> {
            var refunded = current.refund();
            if (refunded.status() != current.status()) {
                payments.updateStatus(refunded);
            }
        }));
    }

    @Override
    @Transactional(readOnly = true)
    public Payment get(UUID orderId) {
        return payments.findByOrderId(orderId).orElseThrow(() -> new PaymentNotFoundException(orderId));
    }
}
