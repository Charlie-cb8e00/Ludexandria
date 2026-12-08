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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RawgServiceTest {

    @Test
    void obtienePlataformasGenerosYEtiquetasYGuardaElJuego() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.setConnectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.setReadTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        JsonNode response = new ObjectMapper().readTree("""
                {
                  "results": [{
                    "name": "Portal 2",
                    "released": "2011-04-18",
                    "rating": 4.6,
                    "background_image": "https://example.test/portal.jpg",
                    "platforms": [
                      {"platform": {"name": "PlayStation 3"}},
                      {"platform": {"name": "PC"}}
                    ],
                    "genres": [{"name": "Puzzle"}],
                    "tags": [{"name": "Funny"}, {"name": "Co-op"}]
                  }]
                }
                """);
        doReturn(response).when(restTemplate).getForObject(any(URI.class), eq(JsonNode.class));
        when(juegoDao.saveOrUpdate(any(Juego.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        RawgService service = new RawgService(juegoDao, builder, "test-api-key");

        ProviderSearchResult result = service.buscar("Portal 2", 20);

        Juego juego = result.juegos().get(0);
        assertEquals(List.of("PlayStation 3", "PC"), juego.getPlataformas());
        assertEquals(List.of("Puzzle", "Funny", "Co-op"), juego.getEtiquetas());
        assertEquals(92.0, juego.getNotaIgdb());
        var uri = org.mockito.ArgumentCaptor.forClass(URI.class);
        verify(restTemplate).getForObject(uri.capture(), eq(JsonNode.class));
        assertEquals("https", uri.getValue().getScheme());
        org.junit.jupiter.api.Assertions.assertTrue(uri.getValue().toString().contains("key=test-api-key"));
        org.junit.jupiter.api.Assertions.assertTrue(uri.getValue().toString().contains("search=Portal%202"));
    }

    @Test
    void noConsultaRawgSiNoHayClaveConfigurada() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(builder.setConnectTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.setReadTimeout(any(Duration.class))).thenReturn(builder);
        when(builder.build()).thenReturn(restTemplate);
        RawgService service = new RawgService(juegoDao, builder, "");

        ProviderSearchResult result = service.buscar("Portal 2", 20);

        assertEquals(List.of(), result.juegos());
        verifyNoInteractions(restTemplate, juegoDao);
    }
}
