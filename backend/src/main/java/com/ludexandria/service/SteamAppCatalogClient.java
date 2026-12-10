package com.ludexandria.service;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ludexandria.model.SteamApp;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

@Service
public class SteamAppCatalogClient {
    private static final URI APP_LIST_URI =
            URI.create("https://api.steampowered.com/ISteamApps/GetAppList/v2/");
    private static final int BATCH_SIZE = 500;
    private static final int MAX_NAME_LENGTH = 255;

    private final RestTemplate restTemplate;
    private final JsonFactory jsonFactory;

    public SteamAppCatalogClient(RestTemplateBuilder restTemplateBuilder, ObjectMapper objectMapper) {
        this.restTemplate = restTemplateBuilder
                .connectTimeout(Duration.ofSeconds(10))
                .readTimeout(Duration.ofMinutes(2))
                .build();
        this.jsonFactory = objectMapper.getFactory();
    }

    public Importacion importar(Consumer<List<SteamApp>> procesarLote) {
        Importacion resultado = restTemplate.execute(
                Objects.requireNonNull(APP_LIST_URI),
                Objects.requireNonNull(HttpMethod.GET),
                null,
                response -> parsear(response.getBody(), procesarLote));
        if (resultado == null) {
            throw new IllegalStateException("Steam no devolvió la lista de aplicaciones.");
        }
        return resultado;
    }

    Importacion parsear(InputStream input, Consumer<List<SteamApp>> procesarLote) throws IOException {
        List<SteamApp> lote = new ArrayList<>(BATCH_SIZE);
        int importadas = 0;
        int omitidas = 0;
        boolean encontrado = false;

        try (JsonParser parser = jsonFactory.createParser(input)) {
            JsonToken token;
            while ((token = parser.nextToken()) != null) {
                if (token != JsonToken.FIELD_NAME || !"apps".equals(parser.currentName())) continue;
                if (parser.nextToken() != JsonToken.START_ARRAY) {
                    throw new IOException("Steam devolvió un campo apps que no es una lista.");
                }
                encontrado = true;
                while (parser.nextToken() == JsonToken.START_OBJECT) {
                    SteamApp app = leerApp(parser);
                    if (app == null) {
                        omitidas++;
                        continue;
                    }
                    lote.add(app);
                    importadas++;
                    if (lote.size() == BATCH_SIZE) {
                        procesarLote.accept(List.copyOf(lote));
                        lote.clear();
                    }
                }
                break;
            }

            if (!encontrado) throw new IOException("Steam no incluyó la lista de aplicaciones.");
            if (importadas == 0) throw new IOException("Steam devolvió una lista de aplicaciones vacía.");
            if (!lote.isEmpty()) procesarLote.accept(List.copyOf(lote));
        }
        return new Importacion(importadas, omitidas);
    }

    private SteamApp leerApp(JsonParser parser) throws IOException {
        long appId = 0;
        String name = null;
        JsonToken token;
        while ((token = parser.nextToken()) != JsonToken.END_OBJECT) {
            if (token == null) throw new IOException("Steam devolvió un objeto de aplicación incompleto.");
            if (token != JsonToken.FIELD_NAME) continue;

            String field = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            if ("appid".equals(field) && valueToken != null && valueToken.isNumeric()) {
                appId = parser.getValueAsLong();
            } else if ("name".equals(field) && valueToken == JsonToken.VALUE_STRING) {
                name = parser.getValueAsString();
            } else {
                parser.skipChildren();
            }
        }

        if (appId < 1 || name == null || name.isBlank() || name.length() > MAX_NAME_LENGTH) {
            return null;
        }
        return new SteamApp(appId, name);
    }

    public record Importacion(int importadas, int omitidas) {
    }
}
