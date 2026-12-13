package com.eshop.payment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.eshop.payment.application.usecase.PaymentUseCaseImpl;
import com.eshop.payment.domain.exception.IdempotencyKeyReusedException;
import com.eshop.payment.domain.exception.PaymentDeclinedException;
import com.eshop.payment.domain.exception.PaymentNotCapturableException;
import com.eshop.payment.domain.exception.PaymentNotFoundException;
import com.eshop.payment.domain.model.GatewayResult;
import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.PaymentRequest;
import com.eshop.payment.domain.model.PaymentStatus;
import com.eshop.payment.domain.model.StoredPayment;
import com.eshop.payment.domain.port.out.PaymentGateway;
import com.eshop.payment.domain.port.out.PaymentLock;
import com.eshop.payment.domain.port.out.PaymentRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

class PaymentUseCaseImplTest {

    private static final UUID ORDER = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String KEY = "key-1";
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    private final PaymentRepository repository = mock(PaymentRepository.class);
    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final PaymentLock lock = mock(PaymentLock.class);
    private PaymentUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        useCase = new PaymentUseCaseImpl(
                repository, gateway, lock, TransactionOperations.withoutTransaction(), Clock.fixed(NOW, ZoneOffset.UTC));
        when(repository.save(any(), any(), any())).thenAnswer(call -> call.getArgument(0));
        when(repository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(repository.findByOrderId(any())).thenReturn(Optional.empty());
    }

    private static PaymentRequest request(String token) {
        return new PaymentRequest(ORDER, new BigDecimal("25.00"), "USD", token);
    }

    private static Payment stored(PaymentStatus status) {
        return new Payment(UUID.randomUUID(), ORDER, new BigDecimal("25.00"), "USD", status, NOW);
    }

    @Test
    void create_whenGatewayApproves_thenAuthorizedAndSavedWithKeyAndHash() {
        var request = request("tok_visa");
        when(gateway.charge(request)).thenReturn(new GatewayResult.Approved());

        var outcome = useCase.create(KEY, request);

        assertThat(outcome.replayed()).isFalse();
        assertThat(outcome.payment().status()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(outcome.payment().createdAt()).isEqualTo(NOW);
        verify(repository).save(outcome.payment(), KEY, request.fingerprint());
    }

    @Test
    void create_whenCreating_thenLocksBeforeLookingUpOrCharging() {
        when(gateway.charge(any())).thenReturn(new GatewayResult.Approved());

        useCase.create(KEY, request("tok_visa"));

        var order = inOrder(lock, repository, gateway);
        order.verify(lock).acquire(KEY, ORDER);
        order.verify(repository).findByIdempotencyKey(KEY);
        order.verify(gateway).charge(any());
    }

    @Test
    void create_whenGatewayDeclines_thenDeclinedIsPersistedAndThenSignalled() {
        when(gateway.charge(any())).thenReturn(new GatewayResult.Declined("card_declined"));

        assertThatThrownBy(() -> useCase.create(KEY, request("tok_declined")))
                .isInstanceOf(PaymentDeclinedException.class);

        verify(repository).save(
                withStatus(PaymentStatus.DECLINED), eq(KEY), eq(request("tok_declined").fingerprint()));
    }

    private static Payment withStatus(PaymentStatus status) {
        return org.mockito.ArgumentMatchers.argThat(payment -> payment.status() == status);
    }

    @Test
    void create_whenSameKeyAndBody_thenReplaysWithoutChargingAgain() {
        var request = request("tok_visa");
        var existing = stored(PaymentStatus.AUTHORIZED);
        when(repository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(new StoredPayment(existing, request.fingerprint())));

        var outcome = useCase.create(KEY, request);

        assertThat(outcome.replayed()).isTrue();
        assertThat(outcome.payment()).isEqualTo(existing);
        verifyNoInteractions(gateway);
        verify(repository, never()).save(any(), any(), any());
    }

    @Test
    void create_whenSameKeyWithAnotherBody_thenKeyReused() {
        var existing = stored(PaymentStatus.AUTHORIZED);
        when(repository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(new StoredPayment(existing, "otra-huella")));

        assertThatThrownBy(() -> useCase.create(KEY, request("tok_visa")))
                .isInstanceOf(IdempotencyKeyReusedException.class);
        verifyNoInteractions(gateway);
    }

    @Test
    void create_whenOrderAlreadyHasAPaymentUnderAnotherKey_thenReplaysThatPayment() {
        var existing = stored(PaymentStatus.AUTHORIZED);
        when(repository.findByOrderId(ORDER)).thenReturn(Optional.of(existing));

        var outcome = useCase.create("otra-clave", request("tok_visa"));

        assertThat(outcome.replayed()).isTrue();
        assertThat(outcome.payment()).isEqualTo(existing);
        verifyNoInteractions(gateway);
    }

    @Test
    void create_whenReplayingADeclinedPayment_thenSignalsDeclinedAgainWithoutCalling() {
        var request = request("tok_declined");
        var declined = stored(PaymentStatus.DECLINED);
        when(repository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(new StoredPayment(declined, request.fingerprint())));

        assertThatThrownBy(() -> useCase.create(KEY, request)).isInstanceOf(PaymentDeclinedException.class);
        verifyNoInteractions(gateway);
    }

    @Test
    void capture_whenAuthorized_thenPersistsCaptured() {
        when(repository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.of(stored(PaymentStatus.AUTHORIZED)));

        useCase.capture(ORDER);

        verify(repository).updateStatus(withStatus(PaymentStatus.CAPTURED));
    }

    @Test
    void capture_whenAlreadyCaptured_thenNothingIsWritten() {
        when(repository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.of(stored(PaymentStatus.CAPTURED)));

        useCase.capture(ORDER);

        verify(repository, never()).updateStatus(any());
    }

    @Test
    void capture_whenRefunded_thenNotCapturable() {
        when(repository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.of(stored(PaymentStatus.REFUNDED)));

        assertThatThrownBy(() -> useCase.capture(ORDER)).isInstanceOf(PaymentNotCapturableException.class);
    }

    @Test
    void capture_whenNoPayment_thenNotFound() {
        when(repository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.capture(ORDER)).isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    void refund_whenAuthorized_thenPersistsRefunded() {
        when(repository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.of(stored(PaymentStatus.AUTHORIZED)));

        useCase.refund(ORDER);

        verify(repository).updateStatus(withStatus(PaymentStatus.REFUNDED));
    }

    @Test
    void refund_whenRefundedDeclinedOrMissing_thenNoEffect() {
        when(repository.findByOrderIdForUpdate(ORDER))
                .thenReturn(Optional.of(stored(PaymentStatus.REFUNDED)))
                .thenReturn(Optional.of(stored(PaymentStatus.DECLINED)))
                .thenReturn(Optional.empty());

        useCase.refund(ORDER);
        useCase.refund(ORDER);
        useCase.refund(ORDER);

        verify(repository, never()).updateStatus(any());
    }

    @Test
    void get_whenExists_thenReturnsItAndWhenMissingThenNotFound() {
        var existing = stored(PaymentStatus.CAPTURED);
        when(repository.findByOrderId(ORDER)).thenReturn(Optional.of(existing));
        assertThat(useCase.get(ORDER)).isEqualTo(existing);

        when(repository.findByOrderId(ORDER)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.get(ORDER)).isInstanceOf(PaymentNotFoundException.class);
    }
}
