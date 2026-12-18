package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.SoldLine;
import java.util.List;

public interface RecordSaleUseCase {

    /** Suma las unidades de un pedido confirmado al ranking de ventas. */
    void recordSale(List<SoldLine> lines);
}
