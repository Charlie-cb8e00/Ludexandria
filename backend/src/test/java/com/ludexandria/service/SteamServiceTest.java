package com.ludexandria.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SteamServiceTest {

    @Test
    void buscarAceptaResultadosMarcadosComoAppPorSteam() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.connectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.readTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode resultados = objectMapper.readTree("""
                {"items":[{"type":"app","id":220,"name":"Half-Life 2"}]}
                """);
        JsonNode detalles = objectMapper.readTree("""
                {"220":{"success":true,"data":{
                  "name":"Half-Life 2",
                  "platforms":{"windows":true,"mac":false,"linux":true},
                  "genres":[{"id":"1","description":"Action"}],
                  "categories":[{"id":2,"description":"Single-player"}]
                }}}
                """);
        doReturn(resultados, detalles).when(restTemplate)
                .getForObject(any(URI.class), eq(JsonNode.class));
        when(juegoDao.saveOrUpdate(any(Juego.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SteamService service = new SteamService(juegoDao, builder);

        ProviderSearchResult response = service.buscar("Half-Life", 20);

        assertEquals(1, response.juegos().size());
        assertEquals("Half-Life 2", response.juegos().get(0).getNombre());
        assertEquals(220L, response.juegos().get(0).getSteamAppId());
        assertEquals(List.of("PC (Microsoft Windows)", "PC (Linux)"),
                response.juegos().get(0).getPlataformas());
        assertEquals(List.of("Action", "Single-player"), response.juegos().get(0).getEtiquetas());
        verify(juegoDao).saveOrUpdate(argThat(juego -> "Half-Life 2".equals(juego.getNombre())));
    }

    @Test
    void reintentaLosDetallesIndividualmenteSiFallaLaPeticionEnLote() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.connectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.readTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode resultados = objectMapper.readTree("""
                {"items":[
                  {"type":"app","id":220,"name":"Half-Life 2"},
                  {"type":"app","id":570,"name":"Dota 2"}
                ]}
                """);
        JsonNode detalleHalfLife = objectMapper.readTree("""
                {"220":{"success":true,"data":{"name":"Half-Life 2: Complete Edition"}}}
                """);
        JsonNode detalleDota = objectMapper.readTree("""
                {"570":{"success":true,"data":{"name":"Dota 2"}}}
                """);
        doReturn(resultados)
                .doThrow(new RestClientException("batch failed"))
                .doReturn(detalleHalfLife)
                .doReturn(detalleDota)
                .when(restTemplate).getForObject(any(URI.class), eq(JsonNode.class));
        when(juegoDao.saveOrUpdate(any(Juego.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SteamService service = new SteamService(juegoDao, builder);

        ProviderSearchResult response = service.buscar("popular", 20);

        assertEquals(List.of("Half-Life 2: Complete Edition", "Dota 2"),
                response.juegos().stream().map(Juego::getNombre).toList());
        assertNull(response.advertencia());
        verify(restTemplate, times(4)).getForObject(any(URI.class), eq(JsonNode.class));
        verify(juegoDao, times(2)).saveOrUpdate(any(Juego.class));
    }

    @Test
    void reintentaLosDetallesDeResultadosQueFaltanEnLaRespuestaEnLote() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.connectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.readTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode resultados = objectMapper.readTree("""
                {"items":[
                  {"type":"app","id":220,"name":"Half-Life 2"},
                  {"type":"app","id":570,"name":"Dota 2"}
                ]}
                """);
        JsonNode detallesLote = objectMapper.readTree("""
                {"220":{"success":true,"data":{"name":"Half-Life 2"}}}
                """);
        JsonNode detalleDota = objectMapper.readTree("""
                {"570":{"success":true,"data":{"name":"Dota 2: Reborn"}}}
                """);
        doReturn(resultados)
                .doReturn(detallesLote)
                .doReturn(detalleDota)
                .when(restTemplate).getForObject(any(URI.class), eq(JsonNode.class));
        when(juegoDao.saveOrUpdate(any(Juego.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProviderSearchResult response = new SteamService(juegoDao, builder).buscar("popular", 20);

        assertEquals(List.of("Half-Life 2", "Dota 2: Reborn"),
                response.juegos().stream().map(Juego::getNombre).toList());
        assertNull(response.advertencia());
        verify(restTemplate, times(3)).getForObject(any(URI.class), eq(JsonNode.class));
    }
}
