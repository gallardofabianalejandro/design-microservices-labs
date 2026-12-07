package com.eshop.monolith.api.web;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eshop.monolith.domain.exception.EmptyCartException;
import com.eshop.monolith.domain.exception.ProductNotFoundException;
import com.eshop.monolith.domain.model.Order;
import com.eshop.monolith.domain.model.Product;
import com.eshop.monolith.domain.model.ShippingAddress;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.domain.port.in.GetCartUseCase;
import com.eshop.monolith.domain.port.in.AddToCartUseCase;
import com.eshop.monolith.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.domain.port.in.ChangeItemQuantityUseCase;
import com.eshop.monolith.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.infrastructure.config.WebSecurityConfig;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ShopController.class)
@Import(WebSecurityConfig.class)
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
@TestPropertySource(properties = {"app.web.username=swn", "app.web.password=test"})
@WithMockUser(username = "swn")
class ShopControllerTest {

    private static final Product LANTERN = new Product(1L, "Camping Lantern", "desc", new BigDecimal("19.99"), "product1.png");
    private static final ShippingAddress ADDRESS = new ShippingAddress("Ana", "Perez", "ana@example.com", "Calle 1");

    private final MockMvc mockMvc;

    @MockitoBean
    private ListProductsUseCase listProducts;

    @MockitoBean
    private GetCartUseCase getCart;

    @MockitoBean
    private AddToCartUseCase addToCart;

    @MockitoBean
    private RemoveFromCartUseCase removeFromCart;

    @MockitoBean
    private ChangeItemQuantityUseCase changeQuantity;

    @MockitoBean
    private CheckoutUseCase checkout;

    @MockitoBean
    private ListOrdersUseCase listOrders;

    ShopControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void products_whenAuthenticated_thenListsTheCatalog() throws Exception {
        when(listProducts.listProducts()).thenReturn(List.of(LANTERN));

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Camping Lantern")))
                .andExpect(content().string(containsString("19.99")));
    }

    @Test
    void pages_whenRendered_thenModelHoldsViewsAndNeverDomainObjects() throws Exception {
        when(listProducts.listProducts()).thenReturn(List.of(LANTERN));
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn").addProduct(LANTERN));
        when(listOrders.listOrders("swn"))
                .thenReturn(List.of(Order.place(ShoppingCart.empty("swn").addProduct(LANTERN), ADDRESS)));

        for (var path : List.of("/products", "/cart", "/checkout", "/orders")) {
            var modelAndView = mockMvc.perform(get(path)).andExpect(status().isOk()).andReturn().getModelAndView();
            org.assertj.core.api.Assertions.assertThat(modelAndView).as("vista en " + path).isNotNull();
            java.util.Objects.requireNonNull(modelAndView).getModel().values().stream()
                    .flatMap(value -> value instanceof java.util.Collection<?> items ? items.stream() : java.util.stream.Stream.of(value))
                    .forEach(value -> org.assertj.core.api.Assertions.assertThat(value.getClass().getName())
                            .as("atributo del modelo en " + path)
                            .doesNotStartWith("com.eshop.monolith.domain.model"));
        }
    }

    @Test
    void products_whenAnonymous_thenRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/products").accept(MediaType.TEXT_HTML).with(anonymous()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void addToCart_whenProductExists_thenAddsItForTheUserAndReturnsTheConfirmation() throws Exception {
        when(addToCart.addToCart("swn", 1L)).thenReturn(ShoppingCart.empty("swn").addProduct(LANTERN));

        mockMvc.perform(post("/products/1/cart").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("agregado")));
        verify(addToCart).addToCart("swn", 1L);
    }

    @Test
    void addToCart_whenProductDoesNotExist_thenAnswers404() throws Exception {
        when(addToCart.addToCart("swn", 99L)).thenThrow(new ProductNotFoundException(99L));

        mockMvc.perform(post("/products/99/cart").with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void cart_whenHasItems_thenShowsLinesAndTotal() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn").addProduct(LANTERN).addProduct(LANTERN));

        mockMvc.perform(get("/cart"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Camping Lantern")))
                .andExpect(content().string(containsString("39.98")));
    }

    @Test
    void cart_whenEmpty_thenInvitesToShop() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn"));

        mockMvc.perform(get("/cart")).andExpect(content().string(containsString("vacio")));
    }

    @Test
    void removeItem_whenCalled_thenRemovesAndRedirectsToCart() throws Exception {
        mockMvc.perform(post("/cart/items/1/remove").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));
        verify(removeFromCart).removeFromCart("swn", 1L);
    }

    @Test
    void changeQuantity_whenValid_thenUpdatesAndRedirectsToCart() throws Exception {
        mockMvc.perform(post("/cart/items/1/quantity").param("quantity", "3").with(csrf()))
                .andExpect(redirectedUrl("/cart"));
        verify(changeQuantity).changeQuantity("swn", 1L, 3);
    }

    @Test
    void changeQuantity_whenDomainRejectsIt_thenRedirectsWithAnError() throws Exception {
        when(changeQuantity.changeQuantity("swn", 1L, 0)).thenThrow(new IllegalArgumentException("quantity debe ser al menos 1"));

        mockMvc.perform(post("/cart/items/1/quantity").param("quantity", "0").with(csrf()))
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void checkoutForm_whenCartHasItems_thenShowsFormAndSummary() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn").addProduct(LANTERN));

        mockMvc.perform(get("/checkout"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("firstName")))
                .andExpect(content().string(containsString("Camping Lantern")));
    }

    @Test
    void checkoutForm_whenCartIsEmpty_thenRedirectsToCart() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn"));

        mockMvc.perform(get("/checkout")).andExpect(redirectedUrl("/cart"));
    }

    @Test
    void checkout_whenFormIsInvalid_thenShowsErrorsAndDoesNotPlaceTheOrder() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn").addProduct(LANTERN));

        mockMvc.perform(post("/checkout")
                        .param("firstName", "")
                        .param("lastName", "Perez")
                        .param("emailAddress", "no-es-un-mail")
                        .param("addressLine", "Calle 1")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("obligatorio")))
                .andExpect(content().string(containsString("email")));
        verify(checkout, never()).checkout(any(), any());
    }

    @Test
    void checkout_whenFormIsValid_thenPlacesTheOrderAndThanksTheUser() throws Exception {
        var order = Order.place(ShoppingCart.empty("swn").addProduct(LANTERN), ADDRESS);
        when(checkout.checkout("swn", ADDRESS)).thenReturn(order);

        mockMvc.perform(post("/checkout")
                        .param("firstName", "Ana")
                        .param("lastName", "Perez")
                        .param("emailAddress", "ana@example.com")
                        .param("addressLine", "Calle 1")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Gracias")));
    }

    @Test
    void checkout_whenCartTurnsOutEmpty_thenRedirectsToCart() throws Exception {
        when(checkout.checkout("swn", ADDRESS)).thenThrow(new EmptyCartException("swn"));

        mockMvc.perform(post("/checkout")
                        .param("firstName", "Ana")
                        .param("lastName", "Perez")
                        .param("emailAddress", "ana@example.com")
                        .param("addressLine", "Calle 1")
                        .with(csrf()))
                .andExpect(redirectedUrl("/cart"));
    }

    @Test
    void orders_whenUserHasOrders_thenListsThem() throws Exception {
        var order = Order.place(ShoppingCart.empty("swn").addProduct(LANTERN), ADDRESS);
        when(listOrders.listOrders("swn")).thenReturn(List.of(order));

        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ana@example.com")))
                .andExpect(content().string(containsString("19.99")));
    }

    @Test
    void orders_whenNone_thenSaysSo() throws Exception {
        when(listOrders.listOrders("swn")).thenReturn(List.of());

        mockMvc.perform(get("/orders")).andExpect(content().string(containsString("Todavia no")));
    }
}
