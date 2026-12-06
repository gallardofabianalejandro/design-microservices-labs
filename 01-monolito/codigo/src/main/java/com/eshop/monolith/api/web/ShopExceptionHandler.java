package com.eshop.monolith.api.web;

import com.eshop.monolith.domain.exception.CartItemNotFoundException;
import com.eshop.monolith.domain.exception.ProductNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Traduce las excepciones de dominio de la tienda a la pagina 404 amigable (solo para ShopController). */
@ControllerAdvice(assignableTypes = ShopController.class)
public class ShopExceptionHandler {

    @ExceptionHandler({ProductNotFoundException.class, CartItemNotFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String notFound() {
        return "error/404";
    }
}
