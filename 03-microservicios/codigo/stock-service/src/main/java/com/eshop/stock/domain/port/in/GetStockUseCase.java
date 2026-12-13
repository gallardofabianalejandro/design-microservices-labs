package com.eshop.stock.domain.port.in;

import com.eshop.stock.domain.model.StockLevel;

public interface GetStockUseCase {

    StockLevel get(long productId);
}
