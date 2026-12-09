package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** API v1 completa contra PostgreSQL real: contrato HTTP, concurrencia optimista e idempotencia del checkout. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
class ApiV1IntegrationTest {

    private static final String ADDRESS =
            "{\"shippingAddress\":{\"firstName\":\"Ana\",\"lastName\":\"Perez\",\"emailAddress\":\"ana@example.com\",\"addressLine\":\"Calle 1\"}}";
    private static final String OTHER_ADDRESS = ADDRESS.replace("Calle 1", "Calle 2");
    private static final String QTY_2 = "{\"quantity\":2}";

    private final MockMvc mvc;

    @Autowired
    ApiV1IntegrationTest(MockMvc mvc) {
        this.mvc = mvc;
    }

    private String newUserToken() throws Exception {
        var user = "u" + UUID.randomUUID().toString().substring(0, 8);
        var body = "{\"username\":\"" + user + "\",\"password\":\"s3cret-pass\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return "Bearer " + login.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
    }

    private String etag(String token) throws Exception {
        return mvc.perform(get("/api/v1/cart").header("Authorization", token))
                .andReturn()
                .getResponse()
                .getHeader("ETag");
    }

    @Test
    void products_whenListed_thenPagedWithDecimalStringPrices() throws Exception {
        var token = newUserToken();

        mvc.perform(get("/api/v1/products?size=3").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.totalElements").value(9))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].price").value("19.99"));
        mvc.perform(get("/api/v1/products?size=1000").header("Authorization", token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void api_whenNoToken_thenUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void cart_whenEmpty_thenVersionZeroAndEtag() throws Exception {
        var token = newUserToken();

        mvc.perform(get("/api/v1/cart").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value("0"));
    }

    @Test
    void cart_whenIfMatchMissingStaleOrInvalid_then428Then412Then400() throws Exception {
        var token = newUserToken();

        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.errorCode").value("IF_MATCH_REQUIRED"));
        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"1\""));
        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.errorCode").value("CART_VERSION_MISMATCH"));
        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "abc")
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cart_whenQuantityOutOfRangeOrProductUnknown_then422Then404() throws Exception {
        var token = newUserToken();

        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
        mvc.perform(put("/api/v1/cart/items/999").header("Authorization", token).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void cart_whenRemovingAbsentItem_thenNotFound() throws Exception {
        var token = newUserToken();

        mvc.perform(delete("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "\"0\""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CART_ITEM_NOT_FOUND"));
    }

    @Test
    void cart_whenTwoClientsWriteWithSameVersion_thenExactlyOneWins() throws Exception {
        var token = newUserToken();
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var calls = java.util.List.of(1, 2).stream()
                    .map(productId -> pool.submit(() -> {
                        start.await();
                        return mvc.perform(put("/api/v1/cart/items/" + productId)
                                        .header("Authorization", token).header("If-Match", "\"0\"")
                                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                                .andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();
            var statuses = new java.util.ArrayList<Integer>();
            for (var call : calls) {
                statuses.add(call.get(20, TimeUnit.SECONDS));
            }

            assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
            assertThat(statuses).filteredOn(s -> s == 412 || s == 409).hasSize(1);
        } catch (AssertionError e) {
            throw e;
        } finally {
            pool.shutdownNow();
        }
        mvc.perform(get("/api/v1/cart").header("Authorization", token)).andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void checkout_whenRetriedWithSameKey_thenSameOrderAndCartEmpty() throws Exception {
        var token = newUserToken();
        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", token).header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content(QTY_2))
                .andExpect(status().isOk());
        var key = UUID.randomUUID().toString();

        var first = mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.total").value("39.98"))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andReturn();
        var location = first.getResponse().getHeader("Location");
        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(header().string("Location", location));
        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(OTHER_ADDRESS))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_REUSED"));

        mvc.perform(get("/api/v1/orders").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(location).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(2));
        assertThat(etag(token)).isEqualTo("\"0\"");
    }

    @Test
    void checkout_whenKeyMissingInvalidOrCartEmpty_then400Then400Then422() throws Exception {
        var token = newUserToken();

        mvc.perform(post("/api/v1/orders").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_REQUIRED"));
        mvc.perform(post("/api/v1/orders").header("Authorization", token).header("Idempotency-Key", "no-uuid")
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("IDEMPOTENCY_KEY_INVALID"));
        mvc.perform(post("/api/v1/orders").header("Authorization", token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("EMPTY_CART"));
    }

    @Test
    void order_whenRequestedByAnotherUser_thenNotFound() throws Exception {
        var owner = newUserToken();
        var intruder = newUserToken();
        mvc.perform(put("/api/v1/cart/items/1").header("Authorization", owner).header("If-Match", "\"0\"")
                .contentType(MediaType.APPLICATION_JSON).content(QTY_2));
        var location = mvc.perform(post("/api/v1/orders").header("Authorization", owner)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(ADDRESS))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location).header("Authorization", intruder)).andExpect(status().isNotFound());
    }

    @Test
    void checkout_whenInvalidAddress_thenValidationErrorWithFields() throws Exception {
        var token = newUserToken();

        mvc.perform(post("/api/v1/orders").header("Authorization", token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":{\"firstName\":\"\",\"lastName\":\"P\",\"emailAddress\":\"x\",\"addressLine\":\"c\"}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
