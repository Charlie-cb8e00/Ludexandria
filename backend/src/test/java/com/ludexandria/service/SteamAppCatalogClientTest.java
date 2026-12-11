package com.ludexandria.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ludexandria.model.SteamApp;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SteamAppCatalogClientTest {

    @Test
    void importaEntradasValidasYOmitelasInvalidas() throws Exception {
        SteamAppCatalogClient client = crearClient();
        List<List<SteamApp>> batches = new ArrayList<>();
        String json = """
                {"applist":{"apps":[
                  {"appid":10,"name":"Juego uno"},
                  {"appid":0,"name":"Sin ID"},
                  {"appid":11,"name":"   "},
                  {"appid":12,"name":"Juego dos"}
                ]}}
                """;

        SteamAppCatalogClient.Importacion resultado = client.parsear(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), batches::add);

        assertEquals(new SteamAppCatalogClient.Importacion(2, 2), resultado);
        assertEquals(List.of(List.of(
                new SteamApp(10, "Juego uno"),
                new SteamApp(12, "Juego dos"))), batches);
    }

    @Test
    void divideLaImportacionEnLotesAcotados() throws Exception {
        SteamAppCatalogClient client = crearClient();
        StringBuilder json = new StringBuilder("{\"applist\":{\"apps\":[");
        for (int appId = 1; appId <= 501; appId++) {
            if (appId > 1) json.append(',');
            json.append("{\"appid\":").append(appId)
                    .append(",\"name\":\"Juego ").append(appId).append("\"}");
        }
        json.append("]}}");
        List<Integer> batchSizes = new ArrayList<>();

        SteamAppCatalogClient.Importacion resultado = client.parsear(
                new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8)),
                batch -> batchSizes.add(batch.size()));

        assertEquals(501, resultado.importadas());
        assertEquals(List.of(500, 1), batchSizes);
    }

    @Test
    void fallaSiSteamNoIncluyeLaListaDeAplicaciones() {
        SteamAppCatalogClient client = crearClient();
        String json = "{\"applist\":{}}";

        assertThrows(IOException.class, () -> client.parsear(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), ignored -> {
                }));
    }

    private SteamAppCatalogClient crearClient() {
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        when(builder.connectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.readTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(mock(RestTemplate.class));
        return new SteamAppCatalogClient(builder, new ObjectMapper());
    }
}
