package com.eshop.stock.api.response;

import com.eshop.stock.domain.model.StockLevel;

public record StockResponse(long productId, int available) {

    public static StockResponse from(StockLevel level) {
        return new StockResponse(level.productId(), level.available());
    }
}
