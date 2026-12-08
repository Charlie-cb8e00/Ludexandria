package com.ludexandria.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class GeminiServiceTest {

    @Test
    void enviaPreferenciasPorHeaderYValidaLosIdsDevueltos() throws Exception {
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        ObjectMapper objectMapper = new ObjectMapper();
        when(builder.setConnectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.setReadTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        ObjectNode response = objectMapper.createObjectNode();
        response.putObject("usageMetadata").put("totalTokenCount", 45);
        String output = objectMapper.writeValueAsString(List.of(
                Map.of("juegoId", 999, "motivo", "No disponible"),
                Map.of("juegoId", 4, "motivo", "Una aventura que encaja con tu ánimo.")
        ));
        response.putArray("candidates").addObject()
                .putObject("content").putArray("parts").addObject().put("text", output);
        URI endpoint = URI.create(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent");
        doReturn(response).when(restTemplate)
                .postForObject(eq(endpoint), any(HttpEntity.class), eq(JsonNode.class));
        GeminiService service = new GeminiService(builder, objectMapper, "test-api-key", "gemini-3.8-flash");

        GeminiService.Resultado results = service.recomendar(
                List.of(new GeminiService.Candidato(
                        4L, "Hades", 120, 90.0, false,
                        List.of("PC (Microsoft Windows)"), List.of("Puzzle"))),
                60,
                "PC",
                "relajado"
        );

        assertEquals(1, results.selecciones().size());
        assertEquals(4L, results.selecciones().get(0).juegoId());
        assertEquals("Una aventura que encaja con tu ánimo.", results.selecciones().get(0).motivo());
        assertEquals(45, results.tokens());
        assertEquals("PC", objectMapper.readTree(results.peticion()).path("plataforma").asText());
        assertEquals(output, results.respuesta());
        var requestCaptor = org.mockito.ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForObject(eq(endpoint), requestCaptor.capture(), eq(JsonNode.class));
        HttpEntity<?> request = requestCaptor.getValue();
        assertEquals("test-api-key", request.getHeaders().getFirst("x-goog-api-key"));
        JsonNode requestBody = objectMapper.readTree(objectMapper.writeValueAsString(request.getBody()));
        assertEquals("application/json", requestBody.path("generationConfig")
                .path("responseMimeType").asText());
        JsonNode input = objectMapper.readTree(requestBody.path("contents")
                .get(0).path("parts").get(0).path("text").asText());
        assertEquals("PC", input.path("plataforma").asText());
        assertEquals("relajado", input.path("animo").asText());
        assertEquals("PC (Microsoft Windows)",
                input.path("juegosDisponibles").get(0).path("plataformas").get(0).asText());
        assertEquals("Puzzle",
                input.path("juegosDisponibles").get(0).path("etiquetas").get(0).asText());
        assertFalse(requestBody.path("systemInstruction").path("parts").get(0)
                .path("text").asText().isBlank());
    }
}
