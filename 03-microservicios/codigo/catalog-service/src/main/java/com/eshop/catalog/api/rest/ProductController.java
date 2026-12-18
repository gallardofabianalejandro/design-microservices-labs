package com.eshop.catalog.api.rest;
import com.nacionservicios.emv.errorhandling.web.ApiV1;

import com.eshop.catalog.api.response.ProductResponse;
import com.eshop.catalog.domain.port.in.GetProductUseCase;
import com.eshop.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.catalog.api.response.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.eshop.catalog.domain.port.in.GetProductsByIdsUseCase;
import com.eshop.catalog.domain.port.in.GetTopSoldUseCase;
import com.eshop.catalog.api.response.TopSoldResponse;
import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import com.eshop.catalog.api.request.ChangePriceRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Catalogo de productos. Sin logica de negocio: delega en el caso de uso. */
@ApiV1
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ListProductsUseCase listProducts;
    private final GetProductUseCase getProduct;

    private final GetProductsByIdsUseCase getProductsByIds;
    private final GetTopSoldUseCase getTopSold;
    private final com.eshop.catalog.domain.port.in.ChangeProductPriceUseCase changePrice;

    public ProductController(ListProductsUseCase listProducts, GetProductUseCase getProduct,
            GetProductsByIdsUseCase getProductsByIds, GetTopSoldUseCase getTopSold,
            com.eshop.catalog.domain.port.in.ChangeProductPriceUseCase changePrice) {
        this.listProducts = listProducts;
        this.getProduct = getProduct;
        this.getProductsByIds = getProductsByIds;
        this.getTopSold = getTopSold;
        this.changePrice = changePrice;
    }

    /** Ranking de ventas: sale de un read model local alimentado por eventos, no de consultar a ordering. */
    @GetMapping("/top-sold")
    public List<TopSoldResponse> topSold(@RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return getTopSold.topSold(limit).stream().map(TopSoldResponse::from).toList();
    }

    /** Hasta 100 productos en una sola llamada y una sola consulta SQL: evita pedirlos de a uno (N+1). */
    @GetMapping("/by-ids")
    public ResponseEntity<List<ProductResponse>> byIds(@RequestParam List<Long> ids) {
        var body = getProductsByIds.getProducts(ids).stream().map(ProductResponse::from).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate()).body(body);
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var body = PageResponse.from(listProducts.listProducts(page, size), ProductResponse::from);
        // El catalogo cambia poco: el navegador lo reutiliza un minuto (private: la API exige sesion).
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate()).body(body);
    }

    /** Solo ADMIN. Invalida el cache de producto y de listados en todas las instancias. */
    @PutMapping("/{id}/price")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductResponse changePrice(@PathVariable long id, @RequestBody @Valid ChangePriceRequest request) {
        return ProductResponse.from(changePrice.changePrice(id, request.price()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable long id) {
        var body = ProductResponse.from(getProduct.getProduct(id));
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate()).body(body);
    }
}
