package com.eshop.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.catalog.application.usecase.CatalogUseCaseImpl;
import com.eshop.catalog.domain.model.Paged;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.out.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CatalogUseCaseImplTest {

    private final ProductRepository repository = mock(ProductRepository.class);
    private final CatalogUseCaseImpl useCase = new CatalogUseCaseImpl(repository);

    @Test
    void listProducts_whenRepositoryHasProducts_thenReturnsTheRequestedPage() {
        var lantern = new Product(8L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png");
        var page = new Paged<>(List.of(lantern), 1, 5, 6);
        when(repository.findAll(1, 5)).thenReturn(page);

        assertThat(useCase.listProducts(1, 5)).isEqualTo(page);
        verify(repository).findAll(1, 5);
    }
}
