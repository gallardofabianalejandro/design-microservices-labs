package com.eshop.monolith.api;
import com.nacionservicios.emv.errorhandling.autoconfigure.ErrorHandlingAutoConfiguration;
import com.nacionservicios.emv.errorhandling.web.ApiV1ExceptionHandler;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eshop.monolith.identity.infrastructure.config.OpenSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Con app.auth.enabled=false la API responde sin credenciales ni CSRF. */
@WebMvcTest(controllers = AuthSwitchTest.ProbeController.class, properties = "app.auth.enabled=false")
@ImportAutoConfiguration(ErrorHandlingAutoConfiguration.class)
@Import({OpenSecurityConfig.class, AuthSwitchTest.ProbeController.class})
class AuthSwitchTest {

    @Autowired
    private MockMvc mockMvc;

    @RestController
    static class ProbeController {

        @GetMapping("/api/probe")
        String read() {
            return "ok";
        }

        @PostMapping("/api/probe")
        String write() {
            return "ok";
        }
    }

    @Test
    void read_whenLoginIsOff_thenAnswersWithoutCredentials() throws Exception {
        mockMvc.perform(get("/api/probe")).andExpect(status().isOk());
    }

    @Test
    void write_whenLoginIsOff_thenNeedsNeitherTokenNorCsrf() throws Exception {
        mockMvc.perform(post("/api/probe")).andExpect(status().isOk());
    }
}
