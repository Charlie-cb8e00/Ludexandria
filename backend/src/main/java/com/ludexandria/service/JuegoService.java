package com.ludexandria.service;

import com.ludexandria.dao.JuegoDao;
import com.ludexandria.dto.JuegoSearchResponse;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.Juego;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class JuegoService {
    private final JuegoDao juegoDao;
    private final RawgService rawgService;
    private final SteamService steamService;

<<<<<<< HEAD
    public JuegoService(JuegoDao juegoDao, GeminiService geminiService, SteamService steamService,
                        ConsumoIaDao consumoIaDao,
                        @Value("${app.gemini.daily-token-limit:20000}") int limiteTokensDiario) {
=======
    public JuegoService(JuegoDao juegoDao, RawgService rawgService, SteamService steamService) {
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
        this.juegoDao = juegoDao;
        this.rawgService = rawgService;
        this.steamService = steamService;
    }

    public List<Juego> buscar(String q, int page, int size) {
        return buscarCatalogo(q, page, size).juegos();
    }

    public JuegoSearchResponse buscarCatalogo(String q, int page, int size) {
        int pagina = Math.max(page, 0);
        int limit = Math.min(Math.max(size, 1), 50);
        long offset = (long) pagina * limit;
        List<String> advertencias = new ArrayList<>();
        if (q != null && !q.isBlank() && pagina == 0) {
            ProviderSearchResult resultadosRawg = rawgService.buscar(q, limit);
            ProviderSearchResult resultadosSteam = steamService.buscar(q, limit);
            if (resultadosRawg.advertencia() != null) advertencias.add(resultadosRawg.advertencia());
            if (resultadosSteam.advertencia() != null) advertencias.add(resultadosSteam.advertencia());
        }
        List<Juego> juegos = juegoDao.search(q, limit, offset);
        return new JuegoSearchResponse(juegos, advertencias, pagina, limit, juegoDao.countSearch(q));
    }

<<<<<<< HEAD
    private ProviderSearchResult buscarConGemini(Long idUsuario, String q, int limit) {
        if (!geminiService.isConfigured()) return ProviderSearchResult.sinResultados();

        int tokensUsados = consumoIaDao.bloquearYConsultarTokensHoy(idUsuario);
        if (tokensUsados >= limiteTokensDiario) {
            return new ProviderSearchResult(List.of(),
                    "Has alcanzado el límite diario de Gemini; se muestran Steam y el catálogo local.");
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
            log.warn("Gemini no pudo buscar juegos; se continuará con los resultados locales y Steam ({})", causa);
            return new ProviderSearchResult(List.of(),
                    "Gemini no está disponible; se muestran Steam y el catálogo local.");
        }
    }

    public Map<String, Boolean> fuentes() {
        return Map.of("steam", true, "gemini", geminiService.isConfigured());
=======
    public Map<String, Boolean> fuentes() {
        return Map.of("steam", true, "rawg", rawgService.isConfigured());
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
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
