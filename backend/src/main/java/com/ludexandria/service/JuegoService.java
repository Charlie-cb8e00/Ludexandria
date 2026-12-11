package com.ludexandria.service;

import com.ludexandria.dao.ConsumoIaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.dto.JuegoSearchResponse;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.Juego;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class JuegoService {
    private static final Logger log = LoggerFactory.getLogger(JuegoService.class);
    private final JuegoDao juegoDao;
    private final GeminiService geminiService;
    private final SteamService steamService;
    private final ConsumoIaDao consumoIaDao;
    private final int limiteTokensDiario;

    public JuegoService(JuegoDao juegoDao, GeminiService geminiService, SteamService steamService,
                        ConsumoIaDao consumoIaDao,
                        @Value("${app.gemini.daily-token-limit:2000000}") int limiteTokensDiario) {
        this.juegoDao = juegoDao;
        this.geminiService = geminiService;
        this.steamService = steamService;
        this.consumoIaDao = consumoIaDao;
        this.limiteTokensDiario = limiteTokensDiario;
    }

    public List<Juego> buscar(Long idUsuario, String q, int page, int size) {
        return buscarCatalogo(idUsuario, q, page, size).juegos();
    }

    @Transactional
    public JuegoSearchResponse buscarCatalogo(Long idUsuario, String q, int page, int size) {
        int pagina = Math.max(page, 0);
        int limit = Math.min(Math.max(size, 1), 50);
        long offset = (long) pagina * limit;
        List<String> advertencias = new ArrayList<>();
        if (q != null && !q.isBlank() && pagina == 0) {
            ProviderSearchResult resultadosGemini = buscarConGemini(idUsuario, q, limit);
            ProviderSearchResult resultadosSteam = steamService.buscar(q, limit);
            if (resultadosGemini.advertencia() != null) advertencias.add(resultadosGemini.advertencia());
            if (resultadosSteam.advertencia() != null) advertencias.add(resultadosSteam.advertencia());
        }
        List<Juego> juegos = juegoDao.search(q, limit, offset);
        return new JuegoSearchResponse(juegos, advertencias, pagina, limit, juegoDao.countSearch(q));
    }

    private ProviderSearchResult buscarConGemini(Long idUsuario, String q, int limit) {
        if (!geminiService.isConfigured()) return ProviderSearchResult.sinResultados();

        int tokensUsados = consumoIaDao.bloquearYConsultarTokensHoy(idUsuario);
        if (tokensUsados >= limiteTokensDiario) {
            return new ProviderSearchResult(List.of(),
                    "Has alcanzado el límite diario de IA; se muestran Steam y el catálogo local.");
        }

        try {
            GeminiService.Busqueda busqueda = geminiService.buscarJuegos(q, limit);
            consumoIaDao.registrarUso(idUsuario, busqueda.tokens());
            List<Juego> juegos = busqueda.juegos().stream()
                    .map(generado -> {
                        Juego juego = new Juego();
                        juego.setNombre(generado.nombre());
                        juego.setPlataformas(generado.plataformas());
                        juego.setEtiquetas(generado.generos());
                        juego.setUltimaActualizacion(Instant.now());
                        return juegoDao.saveOrUpdate(juego);
                    })
                    .toList();
            return new ProviderSearchResult(juegos, null);
        } catch (GeminiService.GeminiException | RestClientException e) {
            String causa = e instanceof RestClientResponseException responseException
                    ? "HTTP " + responseException.getStatusCode()
                    : e.getClass().getSimpleName();
            log.warn("Gemini y Vercel no pudieron buscar juegos; se continuará con los resultados locales y Steam ({})",
                    causa);
            return new ProviderSearchResult(List.of(),
                    "La IA no está disponible; se muestran Steam y el catálogo local.");
        }
    }

    public Map<String, Boolean> fuentes() {
        return Map.of(
                "steam", true,
                "gemini", geminiService.isGeminiConfigured(),
                "vercel", geminiService.isVercelConfigured());
    }

    public Juego porId(Long id) {
        return juegoDao.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Juego no encontrado"));
    }

    /** Seed de prueba para desarrollo local. */
    public Juego crearDemo(String nombre) {
        Juego j = new Juego();
        j.setNombre(nombre);
        j.setResumen("Juego de demostración");
        j.setNotaIgdb(8.0);
        j.setDuracionMinutos(120);
        j.setUrlPortada("https://placehold.co/300x400?text=" + nombre.replace(" ", "+"));
        j.setUltimaActualizacion(Instant.now());
        return juegoDao.insert(j);
    }
}
