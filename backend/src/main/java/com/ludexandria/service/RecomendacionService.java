package com.ludexandria.service;

import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.ConsumoIaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.dto.RecomendacionRequest;
import com.ludexandria.dto.RecomendacionResponse;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Recomienda pendientes del usuario y títulos del catálogo que todavía no tiene.
 */
@Service
public class RecomendacionService {
    private static final Logger log = LoggerFactory.getLogger(RecomendacionService.class);
    private static final int MAX_RECOMENDACIONES = 5;
    private static final int MAX_PENDIENTES = 2;
    private static final int CATALOGO_LIMIT = 100;
    private static final int MAX_CANDIDATOS_PENDIENTES_GEMINI = 15;
    private static final int MAX_CANDIDATOS_CATALOGO_GEMINI = 35;

    private final BibliotecaDao bibliotecaDao;
    private final JuegoDao juegoDao;
    private final BibliotecaService bibliotecaService;
    private final GeminiService geminiService;
    private final ConsumoIaDao consumoIaDao;
    private final int limiteTokensDiario;

    public RecomendacionService(BibliotecaDao bibliotecaDao, JuegoDao juegoDao,
                                BibliotecaService bibliotecaService, GeminiService geminiService,
                                ConsumoIaDao consumoIaDao,
                                @Value("${app.gemini.daily-token-limit:20000}") int limiteTokensDiario) {
        this.bibliotecaDao = bibliotecaDao;
        this.juegoDao = juegoDao;
        this.bibliotecaService = bibliotecaService;
        this.geminiService = geminiService;
        this.consumoIaDao = consumoIaDao;
        this.limiteTokensDiario = limiteTokensDiario;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public RecomendacionResponse recomendar(Long idUsuario, RecomendacionRequest req) {
        bibliotecaService.asegurarCatalogoPopular();
        int tiempo = req.getTiempo() <= 0 ? 60 : req.getTiempo();
        List<BibliotecaItem> pendientes = bibliotecaDao.findByUsuario(idUsuario, "pendiente");
        List<Juego> pendientesValidos = pendientes.stream()
                .map(BibliotecaItem::getJuego)
                .filter(juego -> encajaConTiempo(juego, tiempo))
                .toList();
        List<Juego> noEnBiblioteca = juegoDao.findNotInLibrary(idUsuario, CATALOGO_LIMIT).stream()
                .filter(juego -> encajaConTiempo(juego, tiempo))
                .toList();

        if (!geminiService.isConfigured()) {
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está configurado; se muestran recomendaciones locales.");
        }

        List<GeminiService.Candidato> candidatos = crearCandidatos(pendientesValidos, noEnBiblioteca);
        try {
            int tokensUsados = consumoIaDao.bloquearYConsultarTokensHoy(idUsuario);
            if (tokensUsados >= limiteTokensDiario) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Has alcanzado el límite diario de tokens para recomendaciones con Gemini.");
            }

            GeminiService.Resultado resultado = geminiService
                    .recomendar(candidatos, tiempo, req.getPlataforma(), req.getAnimo());
            consumoIaDao.registrarRecomendacion(
                    idUsuario, resultado.peticion(), resultado.respuesta(), resultado.tokens());
            if (resultado.tokens() > limiteTokensDiario - tokensUsados) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "La solicitud superó el límite diario de tokens para Gemini.");
            }

            List<GeminiService.Seleccion> selecciones = resultado.selecciones();
            selecciones = asegurarMezcla(selecciones, candidatos);
            List<Map<String, Object>> recomendaciones = selecciones
                    .stream()
                    .map(seleccion -> crearRecomendacion(seleccion, candidatos))
                    .toList();
            return new RecomendacionResponse(recomendaciones, null);
        } catch (ApiException e) {
            throw e;
        } catch (GeminiService.GeminiException | RestClientException e) {
            String causa = e instanceof RestClientResponseException responseException
                    ? "HTTP " + responseException.getStatusCode()
                    : e.getClass().getSimpleName();
            log.warn("Gemini no pudo generar recomendaciones; se usará la selección local ({})", causa);
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está disponible; se muestran recomendaciones locales.");
        }
    }

    private List<Map<String, Object>> recomendacionesLocales(
            List<Juego> pendientes, List<Juego> noEnBiblioteca, int tiempo, RecomendacionRequest req) {
        List<Map<String, Object>> out = new ArrayList<>();
        int pendientesIncluidos = 0;
        for (Juego juego : pendientes) {
            if (pendientesIncluidos >= MAX_PENDIENTES || out.size() >= MAX_RECOMENDACIONES) break;
            out.add(recomendacion(juego, true, tiempo, req));
            pendientesIncluidos++;
        }

        for (Juego juego : noEnBiblioteca) {
            if (out.size() >= MAX_RECOMENDACIONES) break;
            out.add(recomendacion(juego, false, tiempo, req));
        }

        for (int i = pendientesIncluidos; i < pendientes.size() && out.size() < MAX_RECOMENDACIONES; i++) {
            out.add(recomendacion(pendientes.get(i), true, tiempo, req));
        }

        return out;
    }

    private List<GeminiService.Candidato> crearCandidatos(List<Juego> pendientes, List<Juego> noEnBiblioteca) {
        List<GeminiService.Candidato> candidatos = new ArrayList<>();
        for (Juego juego : pendientes) {
            if (candidatos.size() >= MAX_CANDIDATOS_PENDIENTES_GEMINI) break;
            candidatos.add(candidato(juego, true));
        }
        for (Juego juego : noEnBiblioteca) {
            if (candidatos.size() >= MAX_CANDIDATOS_PENDIENTES_GEMINI
                    + MAX_CANDIDATOS_CATALOGO_GEMINI) break;
            candidatos.add(candidato(juego, false));
        }
        return candidatos;
    }

    private List<GeminiService.Seleccion> asegurarMezcla(
            List<GeminiService.Seleccion> selecciones, List<GeminiService.Candidato> candidatos) {
        boolean hayPendientes = candidatos.stream().anyMatch(GeminiService.Candidato::enBiblioteca);
        boolean hayNuevos = candidatos.stream().anyMatch(candidato -> !candidato.enBiblioteca());
        if (!hayPendientes || !hayNuevos) return selecciones;

        List<GeminiService.Seleccion> resultado = new ArrayList<>(selecciones);
        boolean recomiendaPendiente = resultado.stream().anyMatch(seleccion ->
                esDeBiblioteca(seleccion.juegoId(), candidatos));
        boolean recomiendaNuevo = resultado.stream().anyMatch(seleccion ->
                !esDeBiblioteca(seleccion.juegoId(), candidatos));

        if (!recomiendaPendiente) {
            agregarSeleccionDeTipo(resultado, candidatos, true);
        }
        if (!recomiendaNuevo) {
            agregarSeleccionDeTipo(resultado, candidatos, false);
        }
        return resultado;
    }

    private boolean esDeBiblioteca(Long juegoId, List<GeminiService.Candidato> candidatos) {
        return candidatos.stream()
                .anyMatch(candidato -> candidato.juegoId().equals(juegoId) && candidato.enBiblioteca());
    }

    private void agregarSeleccionDeTipo(
            List<GeminiService.Seleccion> selecciones,
            List<GeminiService.Candidato> candidatos,
            boolean enBiblioteca) {
        GeminiService.Candidato candidato = candidatos.stream()
                .filter(item -> item.enBiblioteca() == enBiblioteca)
                .filter(item -> selecciones.stream().noneMatch(
                        seleccion -> seleccion.juegoId().equals(item.juegoId())))
                .findFirst()
                .orElseThrow(() -> new GeminiService.GeminiException(
                        "No hay una recomendación alternativa disponible."));
        if (selecciones.size() >= MAX_RECOMENDACIONES) {
            selecciones.remove(selecciones.size() - 1);
        }
        selecciones.add(new GeminiService.Seleccion(
                candidato.juegoId(),
                enBiblioteca ? "Otra opción pendiente de tu biblioteca."
                        : "Una opción del catálogo que aún no tienes."));
    }

    private GeminiService.Candidato candidato(Juego juego, boolean enBiblioteca) {
        return new GeminiService.Candidato(
                juego.getId(), juego.getNombre(), juego.getDuracionMinutos(),
                juego.getNotaIgdb(), enBiblioteca);
    }

    private Map<String, Object> crearRecomendacion(
            GeminiService.Seleccion seleccion, List<GeminiService.Candidato> candidatos) {
        GeminiService.Candidato candidato = candidatos.stream()
                .filter(item -> item.juegoId().equals(seleccion.juegoId()))
                .findFirst()
                .orElseThrow(() -> new GeminiService.GeminiException(
                        "Gemini seleccionó un juego que no está en el catálogo permitido."));
        Juego juego = juegoDao.findById(candidato.juegoId())
                .orElseThrow(() -> new GeminiService.GeminiException(
                        "Uno de los juegos recomendados ya no está disponible."));
        return Map.of(
                "juego", juego,
                "motivo", seleccion.motivo(),
                "enBiblioteca", candidato.enBiblioteca()
        );
    }

    private boolean encajaConTiempo(Juego juego, int tiempo) {
        Integer duracion = juego == null ? null : juego.getDuracionMinutos();
        int tiempoDisponible = tiempo <= 0 ? 60 : tiempo;
        return juego != null && (duracion == null || duracion <= tiempoDisponible);
    }

    private Map<String, Object> recomendacion(Juego juego, boolean enBiblioteca, int tiempo,
                                               RecomendacionRequest req) {
        String motivo = (enBiblioteca
                ? "Está pendiente en tu biblioteca"
                : "Aún no está en tu biblioteca y pertenece al catálogo")
                + " y encaja con " + tiempo + " minutos"
                + (req.getAnimo() == null || req.getAnimo().isBlank()
                ? "" : " y ánimo \"" + req.getAnimo() + "\"")
                + (req.getPlataforma() == null || req.getPlataforma().isBlank()
                ? "" : " en " + req.getPlataforma());
        return Map.of("juego", juego, "motivo", motivo, "enBiblioteca", enBiblioteca);
    }
}
