package com.eshop.catalog.domain.port.out;

import com.eshop.catalog.domain.model.ProductSales;
import com.eshop.catalog.domain.model.SoldLine;
import java.util.List;

/** Read model de ventas: se alimenta con eventos de pedido, no con consultas a ordering. */
public interface ProductSalesRepository {

    /** Suma las unidades a lo ya acumulado de cada producto. */
    void addUnits(List<SoldLine> lines);

    /** Los mas vendidos de mayor a menor; los productos que ya no existen en el catalogo se omiten. */
    List<ProductSales> top(int limit);
}
