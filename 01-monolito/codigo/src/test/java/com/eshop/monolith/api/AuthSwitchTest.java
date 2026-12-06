package com.eshop.monolith.api;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eshop.monolith.api.web.ShopController;
import com.eshop.monolith.domain.model.ShoppingCart;
import com.eshop.monolith.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.domain.port.in.GetCartUseCase;
import com.eshop.monolith.domain.port.in.AddToCartUseCase;
import com.eshop.monolith.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.domain.port.in.ChangeItemQuantityUseCase;
import com.eshop.monolith.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.domain.port.in.ListOrdersUseCase;
import com.eshop.monolith.infrastructure.config.OpenSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Con app.auth.enabled=false no hay login y la tienda usa el usuario fijo del curso ("swn"). */
@WebMvcTest(controllers = ShopController.class, properties = "app.auth.enabled=false")
@Import(OpenSecurityConfig.class)
class AuthSwitchTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void cart_whenLoginIsOff_thenAnswersWithoutCredentialsForTheFixedUser() throws Exception {
        when(getCart.getCart("swn")).thenReturn(ShoppingCart.empty("swn"));

        mockMvc.perform(get("/cart")).andExpect(status().isOk()).andExpect(content().string(containsString("swn")));
    }
}
