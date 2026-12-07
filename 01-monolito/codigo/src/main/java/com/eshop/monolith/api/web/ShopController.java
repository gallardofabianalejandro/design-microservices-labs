package com.eshop.monolith.api.web;

import com.eshop.monolith.api.request.CheckoutRequest;
import com.eshop.monolith.api.response.CartView;
import com.eshop.monolith.api.response.OrderView;
import com.eshop.monolith.api.response.ProductView;
import com.eshop.monolith.domain.port.in.ListProductsUseCase;
import com.eshop.monolith.domain.port.in.GetCartUseCase;
import com.eshop.monolith.domain.port.in.AddToCartUseCase;
import com.eshop.monolith.domain.port.in.RemoveFromCartUseCase;
import com.eshop.monolith.domain.port.in.ChangeItemQuantityUseCase;
import com.eshop.monolith.domain.port.in.CheckoutUseCase;
import com.eshop.monolith.domain.port.in.ListOrdersUseCase;
import jakarta.validation.Valid;
import java.security.Principal;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Paginas de la tienda. Sin logica de negocio: delega en los casos de uso, igual que las paginas Razor del curso. */
@Controller
public class ShopController {

    /** Usuario del curso: sin login (app.auth.enabled=false) todo el trafico es de "swn". */
    static final String DEFAULT_USER = "swn";

    private static final String CART_REDIRECT = "redirect:/cart";

    private final ListProductsUseCase listProducts;
    private final GetCartUseCase getCart;
    private final AddToCartUseCase addToCart;
    private final RemoveFromCartUseCase removeFromCart;
    private final ChangeItemQuantityUseCase changeQuantity;
    private final CheckoutUseCase checkout;
    private final ListOrdersUseCase listOrders;

    public ShopController(ListProductsUseCase listProducts, GetCartUseCase getCart, AddToCartUseCase addToCart,
            RemoveFromCartUseCase removeFromCart, ChangeItemQuantityUseCase changeQuantity, CheckoutUseCase checkout,
            ListOrdersUseCase listOrders) {
        this.listProducts = listProducts;
        this.getCart = getCart;
        this.addToCart = addToCart;
        this.removeFromCart = removeFromCart;
        this.changeQuantity = changeQuantity;
        this.checkout = checkout;
        this.listOrders = listOrders;
    }

    @GetMapping("/products")
    String products(Model model) {
        model.addAttribute("products", listProducts.listProducts().stream().map(ProductView::from).toList());
        return "products";
    }

    @PostMapping("/products/{id}/cart")
    String addToCart(@PathVariable long id, @Nullable Principal principal, Model model) {
        addToCart.addToCart(user(principal), id);
        model.addAttribute("message", "Producto agregado al carrito");
        return "products :: notice";
    }

    @GetMapping("/cart")
    String cart(@Nullable Principal principal, Model model) {
        model.addAttribute("cart", CartView.from(getCart.getCart(user(principal))));
        return "cart";
    }

    @PostMapping("/cart/items/{id}/remove")
    String removeItem(@PathVariable long id, @Nullable Principal principal) {
        removeFromCart.removeFromCart(user(principal), id);
        return CART_REDIRECT;
    }

    @PostMapping("/cart/items/{id}/quantity")
    String changeQuantity(@PathVariable long id, @RequestParam int quantity, @Nullable Principal principal,
            RedirectAttributes redirect) {
        try {
            changeQuantity.changeQuantity(user(principal), id, quantity);
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return CART_REDIRECT;
    }

    @GetMapping("/checkout")
    String checkoutForm(@Nullable Principal principal, Model model) {
        var cart = CartView.from(getCart.getCart(user(principal)));
        if (cart.isEmpty()) {
            return CART_REDIRECT;
        }
        model.addAttribute("cart", cart);
        model.addAttribute("form", CheckoutRequest.empty());
        return "checkout";
    }

    @PostMapping("/checkout")
    String placeOrder(@Valid @ModelAttribute("form") CheckoutRequest form, BindingResult errors,
            @Nullable Principal principal, Model model) {
        var userName = user(principal);
        if (errors.hasErrors()) {
            model.addAttribute("cart", CartView.from(getCart.getCart(userName)));
            return "checkout";
        }
        try {
            model.addAttribute("order", OrderView.from(checkout.checkout(userName, form.toAddress())));
        } catch (com.eshop.monolith.domain.exception.EmptyCartException ex) {
            return CART_REDIRECT;
        }
        return "checkout-done";
    }

    @GetMapping("/orders")
    String orders(@Nullable Principal principal, Model model) {
        model.addAttribute("orders", listOrders.listOrders(user(principal)).stream().map(OrderView::from).toList());
        return "orders";
    }

    private static String user(@Nullable Principal principal) {
        return principal == null ? DEFAULT_USER : principal.getName();
    }
}
