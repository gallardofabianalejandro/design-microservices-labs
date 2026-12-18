package com.eshop.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.eshop.catalog.application.usecase.SalesUseCaseImpl;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.model.ProductSales;
import com.eshop.catalog.domain.model.SoldLine;
import com.eshop.catalog.domain.port.out.ProductSalesRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SalesUseCaseImplTest {

    private final ProductSalesRepository repository = mock(ProductSalesRepository.class);
    private final SalesUseCaseImpl sales = new SalesUseCaseImpl(repository);

    @Test
    void recordSale_whenTheSameProductAppearsTwice_thenAddsItsQuantitiesIntoOneLine() {
        sales.recordSale(List.of(new SoldLine(1L, 2), new SoldLine(2L, 1), new SoldLine(1L, 3)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SoldLine>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).addUnits(captor.capture());
        assertThat(captor.getValue()).containsExactlyInAnyOrder(new SoldLine(1L, 5), new SoldLine(2L, 1));
    }

    @Test
    void recordSale_whenThereAreNoLines_thenTouchesNothing() {
        sales.recordSale(List.of());

        verify(repository, never()).addUnits(anyList());
    }

    @Test
    void recordSale_whenAQuantityIsNotPositive_thenRejectsTheWholeEvent() {
        assertThatThrownBy(() -> sales.recordSale(List.of(new SoldLine(1L, 2), new SoldLine(2L, 0))))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).addUnits(anyList());
    }

    @Test
    void topSold_whenLimitIsValid_thenReturnsTheRepositoryRanking() {
        var lantern = new Product(8L, "Camping Lantern", "d", new BigDecimal("19.99"), "p.png");
        when(repository.top(3)).thenReturn(List.of(new ProductSales(lantern, 7)));

        assertThat(sales.topSold(3)).extracting(ProductSales::units).containsExactly(7L);
    }

    @Test
    void topSold_whenLimitIsOutOfRange_thenRejects() {
        assertThatThrownBy(() -> sales.topSold(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sales.topSold(21)).isInstanceOf(IllegalArgumentException.class);
    }
}
