package com.eshop.catalog.application.usecase;

import com.eshop.catalog.domain.model.ProductSales;
import com.eshop.catalog.domain.model.SoldLine;
import com.eshop.catalog.domain.port.in.GetTopSoldUseCase;
import com.eshop.catalog.domain.port.in.RecordSaleUseCase;
import com.eshop.catalog.domain.port.out.ProductSalesRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesUseCaseImpl implements RecordSaleUseCase, GetTopSoldUseCase {

    private final ProductSalesRepository sales;

    public SalesUseCaseImpl(ProductSalesRepository sales) {
        this.sales = sales;
    }

    @Override
    @Transactional
    public void recordSale(List<SoldLine> lines) {
        var perProduct = new LinkedHashMap<Long, Integer>();
        for (SoldLine line : lines) {
            if (line.quantity() <= 0) {
                throw new IllegalArgumentException("Cantidad no positiva para el producto " + line.productId());
            }
            perProduct.merge(line.productId(), line.quantity(), Integer::sum);
        }
        if (perProduct.isEmpty()) {
            return;
        }
        var merged = new ArrayList<SoldLine>();
        perProduct.forEach((productId, quantity) -> merged.add(new SoldLine(productId, quantity)));
        sales.addUnits(merged);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSales> topSold(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit debe estar entre 1 y " + MAX_LIMIT);
        }
        return sales.top(limit);
    }
}
