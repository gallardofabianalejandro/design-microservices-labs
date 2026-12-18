package com.eshop.catalog.domain.port.in;

import com.eshop.catalog.domain.model.ProductSales;
import java.util.List;

public interface GetTopSoldUseCase {

    int MAX_LIMIT = 20;

    /** Los {@code limit} productos mas vendidos (1 a {@value #MAX_LIMIT}), de mayor a menor. */
    List<ProductSales> topSold(int limit);
}
