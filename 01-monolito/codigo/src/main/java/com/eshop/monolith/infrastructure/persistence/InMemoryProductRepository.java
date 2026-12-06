package com.eshop.monolith.infrastructure.persistence;

import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.port.out.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Catalogo en memoria con los 9 productos de siembra del curso (equivale al DataSeeder de EF Core). */
@Repository
public class InMemoryProductRepository implements ProductRepository {

    private static final List<Product> SEED = List.of(
            product(1, "Solar Powered Flashlight", "A fantastic product for outdoor enthusiasts", "19.99"),
            product(2, "Hiking Poles", "Ideal for camping and hiking trips", "24.99"),
            product(3, "Outdoor Rain Jacket", "This product will keep you warm and dry in all weathers", "49.99"),
            product(4, "Survival Kit", "A must-have for any outdoor adventurer", "99.99"),
            product(5, "Outdoor Backpack", "This backpack is perfect for carrying all your outdoor essentials", "39.99"),
            product(6, "Camping Cookware", "This cookware set is ideal for cooking outdoors", "29.99"),
            product(7, "Camping Stove", "This stove is perfect for cooking outdoors", "49.99"),
            product(8, "Camping Lantern", "This lantern is perfect for lighting up your campsite", "19.99"),
            product(9, "Camping Tent", "This tent is perfect for camping trips", "99.99"));

    @Override
    public List<Product> findAll() {
        return SEED;
    }

    @Override
    public Optional<Product> findById(long id) {
        return SEED.stream().filter(product -> product.id() == id).findFirst();
    }

    private static Product product(long id, String name, String description, String price) {
        return new Product(id, name, description, new BigDecimal(price), "product" + id + ".png");
    }
}
