package com.eshop.catalog.infrastructure.persistence;

import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.model.ProductSales;
import com.eshop.catalog.domain.model.SoldLine;
import com.eshop.catalog.domain.port.out.ProductSalesRepository;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Ranking de ventas en catalog.product_sales (db/migration/V3): un upsert que acumula, sin leer antes de escribir. */
@Repository
public class JdbcProductSalesRepository implements ProductSalesRepository {

    private final JdbcTemplate jdbc;
    private final ProductJpaRepository products;

    public JdbcProductSalesRepository(JdbcTemplate jdbc, ProductJpaRepository products) {
        this.jdbc = jdbc;
        this.products = products;
    }

    @Override
    public void addUnits(List<SoldLine> lines) {
        jdbc.batchUpdate("INSERT INTO catalog.product_sales (product_id, units) VALUES (?, ?) "
                + "ON CONFLICT (product_id) DO UPDATE SET units = catalog.product_sales.units + EXCLUDED.units",
                new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int i) throws SQLException {
                        ps.setLong(1, lines.get(i).productId());
                        ps.setLong(2, lines.get(i).quantity());
                    }

                    @Override
                    public int getBatchSize() {
                        return lines.size();
                    }
                });
    }

    @Override
    public List<ProductSales> top(int limit) {
        var ranking = jdbc.query("SELECT product_id, units FROM catalog.product_sales ORDER BY units DESC, product_id LIMIT ?",
                (rs, i) -> new long[] {rs.getLong("product_id"), rs.getLong("units")}, limit);
        var byId = new HashMap<Long, Product>();
        products.findAllById(ranking.stream().map(r -> r[0]).toList()).forEach(e -> byId.put(e.toDomain().id(), e.toDomain()));
        var result = new ArrayList<ProductSales>();
        for (long[] row : ranking) {
            var product = byId.get(row[0]);
            if (product != null) {
                result.add(new ProductSales(product, row[1]));
            }
        }
        return result;
    }
}
