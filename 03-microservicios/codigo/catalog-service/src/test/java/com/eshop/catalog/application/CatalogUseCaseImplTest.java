package com.eshop.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eshop.catalog.application.usecase.CatalogUseCaseImpl;
import com.eshop.catalog.domain.exception.ProductNotFoundException;
import com.eshop.catalog.domain.model.Paged;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.port.out.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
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

    @Test
    void getProduct_whenItExists_thenReturnsIt() {
        var lantern = new Product(8L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png");
        when(repository.findById(8L)).thenReturn(Optional.of(lantern));

        assertThat(useCase.getProduct(8L)).isEqualTo(lantern);
    }

    @Test
    void getProducts_whenSomeIdsAreMissing_thenReturnsOnlyTheExistingOnesWithASingleRepositoryCall() {
        var lantern = new Product(8L, "Camping Lantern", "desc", new BigDecimal("19.99"), "p8.png");
        when(repository.findByIds(List.of(8L, 99L))).thenReturn(List.of(lantern));

        assertThat(useCase.getProducts(List.of(8L, 99L, 8L))).containsExactly(lantern);
        verify(repository).findByIds(List.of(8L, 99L));
    }

    @Test
    void getProducts_whenMoreThanTheLimit_thenRejects() {
        var tooMany = java.util.stream.LongStream.rangeClosed(1, 101).boxed().toList();

        assertThatThrownBy(() -> useCase.getProducts(tooMany)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getProduct_whenItDoesNotExist_thenThrowsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.getProduct(99L)).isInstanceOf(ProductNotFoundException.class);
    }
}
