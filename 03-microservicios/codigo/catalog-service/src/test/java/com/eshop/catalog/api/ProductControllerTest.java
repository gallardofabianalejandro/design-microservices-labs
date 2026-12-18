package com.eshop.catalog.api;
import com.nacionservicios.emv.errorhandling.autoconfigure.ErrorHandlingAutoConfiguration;
import com.nacionservicios.emv.errorhandling.web.ApiV1ExceptionHandler;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eshop.catalog.api.rest.CatalogExceptionHandler;
import com.eshop.catalog.api.rest.ProductController;
import com.eshop.catalog.domain.model.Paged;
import com.eshop.catalog.domain.model.Product;
import com.eshop.catalog.domain.exception.ProductNotFoundException;
import com.eshop.catalog.domain.port.in.GetProductUseCase;
import com.eshop.catalog.domain.port.in.ListProductsUseCase;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
@AutoConfigureMockMvc(addFilters = false)
@ImportAutoConfiguration(ErrorHandlingAutoConfiguration.class)
@Import({ApiV1ExceptionHandler.class, CatalogExceptionHandler.class})
class ProductControllerTest {

    private final MockMvc mvc;

    @MockitoBean
    private ListProductsUseCase listProducts;

    @MockitoBean
    private GetProductUseCase getProduct;

    @MockitoBean
    private com.eshop.catalog.domain.port.in.GetProductsByIdsUseCase getProductsByIds;

    @MockitoBean
    private com.eshop.catalog.domain.port.in.GetTopSoldUseCase getTopSold;

    @MockitoBean
    private com.eshop.catalog.domain.port.in.ChangeProductPriceUseCase changePrice;

    @Autowired
    ProductControllerTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void list_whenProductsExist_thenReturnsPageWithMoneyAsString() throws Exception {
        var lantern = new Product(8L, "Camping Lantern", "Para el campamento", new BigDecimal("19.99"), "product8.png");
        when(listProducts.listProducts(0, 20)).thenReturn(new Paged<>(List.of(lantern), 0, 20, 1));

        mvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(8))
                .andExpect(jsonPath("$.content[0].price").value("19.99"))
                .andExpect(jsonPath("$.content[0].currency").value("USD"))
                .andExpect(jsonPath("$.content[0].imageUrl").value("product8.png"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void list_whenOk_thenAllowsPrivateCachingForOneMinute() throws Exception {
        when(listProducts.listProducts(0, 20)).thenReturn(new Paged<>(List.of(), 0, 20, 0));

        mvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=60, private"));
    }

    @Test
    void list_whenSizeAboveLimit_thenReturnsProblemWithFieldError() throws Exception {
        mvc.perform(get("/api/v1/products").param("size", "101"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.size").exists());
    }

    @Test
    void list_whenPageIsNegative_thenReturnsProblem() throws Exception {
        mvc.perform(get("/api/v1/products").param("page", "-1"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void get_whenProductExists_thenReturnsItWithMoneyAsString() throws Exception {
        var lantern = new Product(8L, "Camping Lantern", "Para el campamento", new BigDecimal("19.99"), "product8.png");
        when(getProduct.getProduct(8L)).thenReturn(lantern);

        mvc.perform(get("/api/v1/products/8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.name").value("Camping Lantern"))
                .andExpect(jsonPath("$.price").value("19.99"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(header().string("Cache-Control", "max-age=60, private"));
    }

    @Test
    void get_whenProductDoesNotExist_thenReturnsProblemNotFound() throws Exception {
        when(getProduct.getProduct(99L)).thenThrow(new ProductNotFoundException(99L));

        mvc.perform(get("/api/v1/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void byIds_whenIdsGiven_thenReturnsThemInOneCall() throws Exception {
        var lantern = new Product(8L, "Camping Lantern", "d", new BigDecimal("19.99"), "product8.png");
        when(getProductsByIds.getProducts(List.of(8L, 99L))).thenReturn(List.of(lantern));

        mvc.perform(get("/api/v1/products/by-ids").param("ids", "8,99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(8))
                .andExpect(jsonPath("$[0].price").value("19.99"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void byIds_whenIdsAreNotNumbers_thenUnprocessable() throws Exception {
        mvc.perform(get("/api/v1/products/by-ids").param("ids", "8,abc")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void byIds_whenIdsMissing_thenBadRequest() throws Exception {
        mvc.perform(get("/api/v1/products/by-ids")).andExpect(status().isBadRequest());
    }

    @Test
    void topSold_whenThereAreSales_thenReturnsTheRankingWithUnits() throws Exception {
        var lantern = new Product(8L, "Camping Lantern", "Para el campamento", new BigDecimal("19.99"), "product8.png");
        when(getTopSold.topSold(3)).thenReturn(List.of(new com.eshop.catalog.domain.model.ProductSales(lantern, 12)));

        mvc.perform(get("/api/v1/products/top-sold?limit=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productId").value(8))
                .andExpect(jsonPath("$[0].name").value("Camping Lantern"))
                .andExpect(jsonPath("$[0].units").value(12));
    }

    @Test
    void topSold_whenNoLimitIsGiven_thenUsesFive() throws Exception {
        when(getTopSold.topSold(5)).thenReturn(List.of());

        mvc.perform(get("/api/v1/products/top-sold")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void topSold_whenLimitIsOutOfRange_thenValidationError() throws Exception {
        mvc.perform(get("/api/v1/products/top-sold?limit=0")).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/api/v1/products/top-sold?limit=21")).andExpect(status().isUnprocessableContent());
    }
}
