package com.eshop.basket.api;
import com.nacionservicios.emv.errorhandling.autoconfigure.ErrorHandlingAutoConfiguration;
import com.nacionservicios.emv.errorhandling.web.ApiV1ExceptionHandler;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eshop.basket.api.rest.BasketExceptionHandler;
import com.eshop.basket.api.rest.CartController;
import com.eshop.basket.domain.exception.CartConcurrentModificationException;
import com.eshop.basket.domain.exception.CartItemNotFoundException;
import com.eshop.basket.domain.exception.CartVersionMismatchException;
import com.eshop.basket.domain.exception.CatalogUnavailableException;
import com.eshop.basket.domain.exception.ProductNotFoundException;
import com.eshop.basket.domain.model.CatalogProduct;
import com.eshop.basket.domain.model.ShoppingCart;
import com.eshop.basket.domain.port.in.ClearCartUseCase;
import com.eshop.basket.domain.port.in.GetCartUseCase;
import com.eshop.basket.domain.port.in.RemoveFromCartUseCase;
import com.eshop.basket.domain.port.in.SetCartItemQuantityUseCase;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(CartController.class)
@AutoConfigureMockMvc(addFilters = false)
@ImportAutoConfiguration(ErrorHandlingAutoConfiguration.class)
@Import({ApiV1ExceptionHandler.class, BasketExceptionHandler.class})
class CartControllerTest {

    private static final String QTY = "{\"quantity\":2}";
    private static final CatalogProduct LANTERN = new CatalogProduct(8L, "Camping Lantern", new BigDecimal("19.99"));

    private final MockMvc mvc;

    @MockitoBean
    private GetCartUseCase getCart;

    @MockitoBean
    private SetCartItemQuantityUseCase setQuantity;

    @MockitoBean
    private RemoveFromCartUseCase removeFromCart;

    @MockitoBean
    private ClearCartUseCase clearCart;

    @Autowired
    CartControllerTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request) {
        return request.principal(new UsernamePasswordAuthenticationToken("swn", null));
    }

    private static MockHttpServletRequestBuilder putQty(String ifMatch) {
        var request = as(put("/api/v1/cart/items/8")).contentType(MediaType.APPLICATION_JSON).content(QTY);
        return ifMatch == null ? request : request.header("If-Match", ifMatch);
    }

    @Test
    void get_whenCartExists_thenReturnsItWithEtagAndMoneyAsString() throws Exception {
        when(getCart.getCart("swn")).thenReturn(new ShoppingCart("swn", ShoppingCart.empty("swn").addProduct(LANTERN).items(), 3));

        mvc.perform(as(get("/api/v1/cart")))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"3\""))
                .andExpect(jsonPath("$.items[0].name").value("Camping Lantern"))
                .andExpect(jsonPath("$.items[0].unitPrice").value("19.99"))
                .andExpect(jsonPath("$.total").value("19.99"));
    }

    @Test
    void put_whenVersionGiven_thenSetsQuantityForTheTokenUser() throws Exception {
        when(setQuantity.setQuantity("swn", 8L, 2, 0)).thenReturn(ShoppingCart.empty("swn").setQuantity(LANTERN, 2));

        mvc.perform(putQty("\"0\"")).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void put_whenIfMatchMissingOrInvalid_then428Then400() throws Exception {
        mvc.perform(putQty(null)).andExpect(status().isPreconditionRequired()).andExpect(jsonPath("$.errorCode").value("IF_MATCH_REQUIRED"));
        mvc.perform(putQty("abc")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("IF_MATCH_INVALID"));
    }

    @Test
    void put_whenQuantityOutOfRange_thenValidationError() throws Exception {
        mvc.perform(as(put("/api/v1/cart/items/8")).header("If-Match", "\"0\"").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
    }

    @Test
    void put_whenVersionIsStale_thenPreconditionFailed() throws Exception {
        when(setQuantity.setQuantity(anyString(), anyLong(), org.mockito.ArgumentMatchers.anyInt(), anyLong()))
                .thenThrow(new CartVersionMismatchException(0, 1));

        mvc.perform(putQty("\"0\"")).andExpect(status().isPreconditionFailed()).andExpect(jsonPath("$.errorCode").value("CART_VERSION_MISMATCH"));
    }

    @Test
    void put_whenTwoWritersCollide_thenConflict() throws Exception {
        when(setQuantity.setQuantity(anyString(), anyLong(), org.mockito.ArgumentMatchers.anyInt(), anyLong()))
                .thenThrow(new CartConcurrentModificationException("swn"));

        mvc.perform(putQty("\"0\"")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("CART_CONCURRENT_MODIFICATION"));
    }

    @Test
    void put_whenProductDoesNotExist_thenNotFound() throws Exception {
        when(setQuantity.setQuantity(anyString(), anyLong(), org.mockito.ArgumentMatchers.anyInt(), anyLong()))
                .thenThrow(new ProductNotFoundException(8));

        mvc.perform(putQty("\"0\"")).andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void put_whenCatalogIsDown_thenServiceUnavailableWithRetryAfter() throws Exception {
        when(setQuantity.setQuantity(anyString(), anyLong(), org.mockito.ArgumentMatchers.anyInt(), anyLong()))
                .thenThrow(new CatalogUnavailableException("caido"));

        mvc.perform(putQty("\"0\""))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.errorCode").value("CATALOG_UNAVAILABLE"));
    }

    @Test
    void delete_whenItemMissing_thenNotFound() throws Exception {
        when(removeFromCart.removeFromCart("swn", 8L, 1)).thenThrow(new CartItemNotFoundException(8));

        mvc.perform(as(delete("/api/v1/cart/items/8")).header("If-Match", "\"1\""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CART_ITEM_NOT_FOUND"));
    }

    @Test
    void delete_whenRemovingAnItem_thenReturnsTheCart() throws Exception {
        when(removeFromCart.removeFromCart("swn", 8L, 1)).thenReturn(ShoppingCart.empty("swn"));

        mvc.perform(as(delete("/api/v1/cart/items/8")).header("If-Match", "\"1\"")).andExpect(status().isOk());
    }

    @Test
    void clear_whenVersionMatches_thenNoContent() throws Exception {
        mvc.perform(as(delete("/api/v1/cart")).header("If-Match", "\"4\"")).andExpect(status().isNoContent());

        verify(clearCart).clearCart("swn", 4);
    }

    @Test
    void clear_whenVersionIsStaleOrMissing_then412Then428() throws Exception {
        doThrow(new CartVersionMismatchException(4, 5)).when(clearCart).clearCart("swn", 4);

        mvc.perform(as(delete("/api/v1/cart")).header("If-Match", "\"4\"")).andExpect(status().isPreconditionFailed());
        mvc.perform(as(delete("/api/v1/cart"))).andExpect(status().isPreconditionRequired());
    }
}
