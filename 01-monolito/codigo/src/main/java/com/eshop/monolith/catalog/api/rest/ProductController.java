package com.eshop.monolith.catalog.api.rest;

import com.eshop.monolith.catalog.api.response.ProductResponse;
import com.eshop.monolith.catalog.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.shared.api.response.PageResponse;
import com.eshop.monolith.shared.api.rest.ApiV1;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Catalogo de productos. Sin logica de negocio: delega en el caso de uso. */
@ApiV1
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ListProductsUseCase listProducts;

    public ProductController(ListProductsUseCase listProducts) {
        this.listProducts = listProducts;
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var body = PageResponse.from(listProducts.listProducts(page, size), ProductResponse::from);
        // El catalogo cambia poco: el navegador lo reutiliza un minuto (private: la API exige sesion).
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate()).body(body);
    }
}
