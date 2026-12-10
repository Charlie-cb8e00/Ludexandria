package com.ludexandria.config;

import com.ludexandria.controller.RecomendacionController;
import com.ludexandria.security.JwtAuthFilter;
import com.ludexandria.security.JwtService;
import com.ludexandria.service.RecomendacionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RecomendacionController.class)
@Import({SecurityConfig.class, SecurityConfigTest.JwtFilterTestConfiguration.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173")
class SecurityConfigTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void responde401SiSePidenRecomendacionesSinSesion() throws Exception {
        mockMvc.perform(post("/api/recomendaciones"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void responde401SiElTokenEsInvalido() throws Exception {
        mockMvc.perform(post("/api/recomendaciones")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class JwtFilterTestConfiguration {
        @Bean
        JwtAuthFilter jwtAuthFilter() {
            return new JwtAuthFilter(mock(JwtService.class));
        }

        @Bean
        RecomendacionService recomendacionService() {
            return mock(RecomendacionService.class);
        }
    }
}
