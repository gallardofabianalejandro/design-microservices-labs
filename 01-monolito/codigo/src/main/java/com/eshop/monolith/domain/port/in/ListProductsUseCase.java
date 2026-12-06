package com.eshop.monolith.domain.port.in;

import com.eshop.monolith.domain.model.Product;
import java.util.List;

public interface ListProductsUseCase {

    List<Product> listProducts();
}
