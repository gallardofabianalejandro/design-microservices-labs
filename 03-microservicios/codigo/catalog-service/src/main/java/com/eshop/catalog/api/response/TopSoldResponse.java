package com.eshop.catalog.api.response;

import com.eshop.catalog.domain.model.ProductSales;

public record TopSoldResponse(long productId, String name, long units) {
    public static TopSoldResponse from(ProductSales sales) {
        return new TopSoldResponse(sales.product().id(), sales.product().name(), sales.units());
    }
}
