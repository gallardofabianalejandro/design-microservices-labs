package com.eshop.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.payment.domain.exception.PaymentNotCapturableException;
import com.eshop.payment.domain.model.Payment;
import com.eshop.payment.domain.model.PaymentRequest;
import com.eshop.payment.domain.model.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final UUID ORDER = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private static PaymentRequest request(String amount, String token) {
        return new PaymentRequest(ORDER, new BigDecimal(amount), "USD", token);
    }

    private static Payment payment(PaymentStatus status) {
        return new Payment(UUID.randomUUID(), ORDER, new BigDecimal("10.00"), "USD", status, Instant.EPOCH);
    }

    @Test
    void authorize_whenRequestIsValid_thenAuthorizedWithTheRequestData() {
        var created = Payment.authorized(request("10.50", "tok_visa"), Instant.EPOCH);

        assertThat(created.status()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(created.orderId()).isEqualTo(ORDER);
        assertThat(created.amount()).isEqualByComparingTo("10.50");
        assertThat(created.id()).isNotNull();
    }

    @Test
    void decline_whenRequestIsValid_thenDeclined() {
        assertThat(Payment.declined(request("10.00", "tok_declined"), Instant.EPOCH).status())
                .isEqualTo(PaymentStatus.DECLINED);
    }

    @Test
    void request_whenAmountIsNotPositiveOrHasMoreThanTwoDecimals_thenRejected() {
        assertThatThrownBy(() -> request("0.00", "tok_visa")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> request("-1.00", "tok_visa")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> request("1.005", "tok_visa")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void request_whenTokenOrCurrencyBlank_thenRejected() {
        assertThatThrownBy(() -> request("1.00", " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentRequest(ORDER, BigDecimal.ONE, "us", "tok_visa"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toString_whenRequestHoldsAToken_thenTheTokenIsNeverPrinted() {
        assertThat(request("1.00", "tok_visa_4242424242424242").toString()).doesNotContain("4242").doesNotContain("tok_visa");
    }

    @Test
    void fingerprint_whenSameContent_thenSameHashAndScaleDoesNotMatter() {
        assertThat(request("10", "tok_visa").fingerprint()).isEqualTo(request("10.00", "tok_visa").fingerprint());
    }

    @Test
    void fingerprint_whenAnyFieldChanges_thenDifferentHash() {
        var base = request("10.00", "tok_visa").fingerprint();

        assertThat(request("10.01", "tok_visa").fingerprint()).isNotEqualTo(base);
        assertThat(request("10.00", "tok_other").fingerprint()).isNotEqualTo(base);
        assertThat(new PaymentRequest(UUID.randomUUID(), BigDecimal.TEN, "USD", "tok_visa").fingerprint())
                .isNotEqualTo(base);
        assertThat(new PaymentRequest(ORDER, BigDecimal.TEN, "EUR", "tok_visa").fingerprint()).isNotEqualTo(base);
    }

    @Test
    void capture_whenAuthorized_thenCaptured() {
        assertThat(payment(PaymentStatus.AUTHORIZED).capture().status()).isEqualTo(PaymentStatus.CAPTURED);
    }

    @Test
    void capture_whenAlreadyCaptured_thenSameState() {
        assertThat(payment(PaymentStatus.CAPTURED).capture().status()).isEqualTo(PaymentStatus.CAPTURED);
    }

    @Test
    void capture_whenRefundedOrDeclined_thenNotCapturable() {
        assertThatThrownBy(() -> payment(PaymentStatus.REFUNDED).capture())
                .isInstanceOf(PaymentNotCapturableException.class);
        assertThatThrownBy(() -> payment(PaymentStatus.DECLINED).capture())
                .isInstanceOf(PaymentNotCapturableException.class);
    }

    @Test
    void refund_whenAuthorizedOrCaptured_thenRefunded() {
        assertThat(payment(PaymentStatus.AUTHORIZED).refund().status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment(PaymentStatus.CAPTURED).refund().status()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void refund_whenRefundedOrDeclined_thenNothingChanges() {
        assertThat(payment(PaymentStatus.REFUNDED).refund().status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment(PaymentStatus.DECLINED).refund().status()).isEqualTo(PaymentStatus.DECLINED);
    }
}
