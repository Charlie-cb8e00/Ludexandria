package com.ludexandria.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SteamServiceTest {

    @Test
    void buscarAceptaResultadosMarcadosComoAppPorSteam() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.setConnectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.setReadTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode resultados = objectMapper.readTree("""
                {"items":[{"type":"app","id":220,"name":"Half-Life 2"}]}
                """);
        JsonNode detalles = objectMapper.readTree("""
                {"220":{"success":true,"data":{"name":"Half-Life 2"}}}
                """);
        doReturn(resultados, detalles).when(restTemplate)
                .getForObject(any(URI.class), eq(JsonNode.class));
        when(juegoDao.saveOrUpdate(any(Juego.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SteamService service = new SteamService(juegoDao, builder);

        ProviderSearchResult response = service.buscar("Half-Life", 20);

        assertEquals(1, response.juegos().size());
        assertEquals("Half-Life 2", response.juegos().get(0).getNombre());
        verify(juegoDao).saveOrUpdate(argThat(juego -> "Half-Life 2".equals(juego.getNombre())));
    }
}
