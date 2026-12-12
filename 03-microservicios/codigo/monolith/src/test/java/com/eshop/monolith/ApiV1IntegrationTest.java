package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Pedidos contra PostgreSQL real, con el carrito simulado: contrato HTTP, idempotencia y degradacion si el carrito cae. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, FakeCartConfig.class})
@ActiveProfiles("test")
class ApiV1IntegrationTest {

    private static final String ADDRESS =
            "{\"shippingAddress\":{\"firstName\":\"Ana\",\"lastName\":\"Perez\",\"emailAddress\":\"ana@example.com\",\"addressLine\":\"Calle 1\"}}";
    private static final String OTHER_ADDRESS = ADDRESS.replace("Calle 1", "Calle 2");

    private record Session(String user, String bearer) {
    }

    private final MockMvc mvc;
    private final FakeCartConfig.FakeCarts carts;

    @Autowired
    ApiV1IntegrationTest(MockMvc mvc, FakeCartConfig.FakeCarts carts) {
        this.mvc = mvc;
        this.carts = carts;
    }

    @AfterEach
    void cartServiceBackUp() {
        carts.down(false);
    }

    private Session newUser() throws Exception {
        var user = "u" + UUID.randomUUID().toString().substring(0, 8);
        var body = "{\"username\":\"" + user + "\",\"password\":\"s3cret-pass\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new Session(user, "Bearer " + login.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1"));
    }

    private org.springframework.test.web.servlet.ResultActions checkout(Session s, String key, String address) throws Exception {
        return mvc.perform(post("/api/v1/orders").header("Authorization", s.bearer()).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(address));
    }

    @Test
    void api_whenNoToken_thenUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
    }

    @Test
    void checkout_whenRetriedWithSameKey_thenSameOrderAndCartCleared() throws Exception {
        var s = newUser();
        carts.put(s.user(), 1, 2);
        var key = UUID.randomUUID().toString();

        var first = checkout(s, key, ADDRESS)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.total").value("39.98"))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andReturn();
        var location = first.getResponse().getHeader("Location");
        assertThat(carts.isEmpty(s.user())).isTrue();
        checkout(s, key, ADDRESS)
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(header().string("Location", location));
        checkout(s, key, OTHER_ADDRESS)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_REUSED"));

        mvc.perform(get("/api/v1/orders").header("Authorization", s.bearer()))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(location).header("Authorization", s.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void checkout_whenKeyMissingInvalidOrCartEmpty_then400Then400Then422() throws Exception {
        var s = newUser();

        mvc.perform(post("/api/v1/orders").header("Authorization", s.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_REQUIRED"));
        checkout(s, "no-uuid", ADDRESS)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_INVALID"));
        checkout(s, UUID.randomUUID().toString(), ADDRESS)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("EMPTY_CART"));
    }

    @Test
    void checkout_whenCartServiceIsDown_thenServiceUnavailableAndNoOrderIsCreated() throws Exception {
        var s = newUser();
        carts.put(s.user(), 1, 1);
        carts.down(true);
        var key = UUID.randomUUID().toString();

        checkout(s, key, ADDRESS)
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.errorCode").value("BASKET_UNAVAILABLE"));
        mvc.perform(get("/api/v1/orders").header("Authorization", s.bearer()))
                .andExpect(jsonPath("$.totalElements").value(0));

        carts.down(false);
        checkout(s, key, ADDRESS).andExpect(status().isCreated());
    }

    @Test
    void order_whenRequestedByAnotherUser_thenNotFound() throws Exception {
        var owner = newUser();
        var intruder = newUser();
        carts.put(owner.user(), 1, 2);
        var location = checkout(owner, UUID.randomUUID().toString(), ADDRESS).andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location).header("Authorization", intruder.bearer())).andExpect(status().isNotFound());
    }

    @Test
    void checkout_whenInvalidAddress_thenValidationErrorWithFields() throws Exception {
        var s = newUser();

        checkout(s, UUID.randomUUID().toString(),
                        "{\"shippingAddress\":{\"firstName\":\"\",\"lastName\":\"P\",\"emailAddress\":\"x\",\"addressLine\":\"c\"}}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
