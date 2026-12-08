package com.ludexandria.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class RawgService {
    private static final Logger log = LoggerFactory.getLogger(RawgService.class);
    private static final String GAMES_URL = "https://api.rawg.io/api/games";

    private final JuegoDao juegoDao;
    private final RestTemplate restTemplate;
    private final String apiKey;

    public RawgService(
            JuegoDao juegoDao,
            RestTemplateBuilder restTemplateBuilder,
            @Value("${app.rawg.api-key:}") String apiKey) {
        this.juegoDao = juegoDao;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(3))
                .setReadTimeout(Duration.ofSeconds(8))
                .build();
        this.apiKey = apiKey;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public ProviderSearchResult buscar(String texto, int limite) {
        if (!isConfigured() || texto == null || texto.isBlank()) return ProviderSearchResult.sinResultados();

        URI uri = UriComponentsBuilder.fromUriString(GAMES_URL)
                .queryParam("key", apiKey)
                .queryParam("search", texto.trim())
                .queryParam("page_size", Math.min(Math.max(limite, 1), 20))
                .build()
                .encode()
                .toUri();

        JsonNode response;
        try {
            response = restTemplate.getForObject(uri, JsonNode.class);
        } catch (RestClientException e) {
            log.warn("No se pudo consultar RAWG; se continuará con los resultados locales y Steam.", e);
            return new ProviderSearchResult(List.of(),
                    "RAWG no está disponible; se muestran los resultados de otras fuentes.");
        }

        JsonNode results = response == null ? null : response.path("results");
        if (results == null || !results.isArray()) {
            log.warn("RAWG devolvió una respuesta vacía o con formato inesperado.");
            return new ProviderSearchResult(List.of(), "RAWG devolvió una respuesta no válida.");
        }

        List<Juego> juegos = new ArrayList<>();
        for (JsonNode result : results) {
            String nombre = result.path("name").asText("").trim();
            if (nombre.isBlank()) continue;

            Juego juego = new Juego();
            juego.setNombre(nombre);
            if (result.path("released").isTextual()) {
                try {
                    juego.setFechaSalida(LocalDate.parse(result.path("released").asText()));
                } catch (DateTimeParseException e) {
                    log.debug("RAWG devolvió una fecha de lanzamiento no válida para '{}'.", nombre);
                }
            }
            if (result.path("rating").isNumber()) {
                juego.setNotaIgdb(result.path("rating").asDouble() * 20);
            }
            String portada = result.path("background_image").asText("");
            if (!portada.isBlank()) juego.setUrlPortada(portada);
            juego.setPlataformas(nombresPlataforma(result.path("platforms")));
            juego.setEtiquetas(nombres(result.path("genres"), "name"));
            List<String> etiquetas = new ArrayList<>(juego.getEtiquetas());
            etiquetas.addAll(nombres(result.path("tags"), "name"));
            juego.setEtiquetas(etiquetas.stream().distinct().toList());
            juego.setUltimaActualizacion(Instant.now());
            juegos.add(juegoDao.saveOrUpdate(juego));
        }
        return new ProviderSearchResult(juegos, null);
    }

    private List<String> nombresPlataforma(JsonNode platforms) {
        if (!platforms.isArray()) return List.of();
        List<String> nombres = new ArrayList<>();
        for (JsonNode item : platforms) {
            String nombre = item.path("platform").path("name").asText("").trim();
            if (!nombre.isBlank()) nombres.add(nombre);
        }
        return nombres.stream().distinct().toList();
    }

    private List<String> nombres(JsonNode items, String field) {
        if (!items.isArray()) return List.of();
        List<String> nombres = new ArrayList<>();
        for (JsonNode item : items) {
            String nombre = item.path(field).asText("").trim();
            if (!nombre.isBlank()) nombres.add(nombre);
        }
        return nombres.stream().distinct().toList();
    }
}
