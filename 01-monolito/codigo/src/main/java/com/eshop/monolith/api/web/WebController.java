package com.eshop.monolith.api.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Paginas publicas: inicio y login. La tienda vive en ShopController. */
@Controller
public class WebController {

    @GetMapping("/")
    String index() {
        return "index";
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }
}
