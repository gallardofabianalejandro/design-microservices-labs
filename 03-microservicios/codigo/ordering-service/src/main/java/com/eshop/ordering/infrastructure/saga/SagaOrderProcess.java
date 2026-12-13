package com.eshop.ordering.infrastructure.saga;

import com.eshop.ordering.domain.model.Order;
import com.eshop.ordering.domain.model.StockLine;
import com.eshop.ordering.domain.port.out.OrderProcess;
import com.nacionservicios.emv.saga.SagaDefinition;
import com.nacionservicios.emv.saga.SagaOrchestrator;
import org.springframework.stereotype.Component;

/** Arranca la saga del checkout en la misma transaccion que guarda el pedido; el trabajo corre en segundo plano. */
@Component
class SagaOrderProcess implements OrderProcess {

    private final SagaOrchestrator orchestrator;
    private final SagaDefinition<CheckoutData> checkout;

    SagaOrderProcess(SagaOrchestrator orchestrator, SagaDefinition<CheckoutData> checkout) {
        this.orchestrator = orchestrator;
        this.checkout = checkout;
    }

    @Override
    public void start(Order order, String paymentToken, long cartVersion) {
        var lines = order.items().stream().map(i -> new StockLine(i.productId(), i.quantity())).toList();
        orchestrator.start(checkout, order.id().toString(),
                new CheckoutData(order.id(), order.totalPrice(), paymentToken, cartVersion, lines));
    }
}
