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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Recomienda pendientes del usuario y títulos del catálogo que todavía no tiene.
 */
@Service
public class RecomendacionService {
    private static final Logger log = LoggerFactory.getLogger(RecomendacionService.class);
    private static final int MAX_RECOMENDACIONES = 5;
    private static final int MAX_EN_BIBLIOTECA = 2;
    private static final int CATALOGO_LIMIT = 100;
    private static final int MAX_CANDIDATOS_PENDIENTES_GEMINI = 15;
    private static final int MAX_CANDIDATOS_CATALOGO_GEMINI = 35;
    private static final Set<String> ESTADOS_RECOMENDABLES = Set.of("pendiente", "jugando");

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
        List<BibliotecaItem> biblioteca = bibliotecaDao.findByUsuario(idUsuario, null);
        List<CandidatoLocal> pendientesValidos = biblioteca.stream()
                .filter(item -> ESTADOS_RECOMENDABLES.contains(item.getEstado()))
                .filter(item -> encajaConTiempo(item.getJuego(), tiempo))
                .map(item -> new CandidatoLocal(item.getJuego(), true, item.getEstado(), item.getNotaPersonal()))
                .toList();
        List<CandidatoLocal> noEnBiblioteca = juegoDao.findNotInLibrary(idUsuario, CATALOGO_LIMIT).stream()
                .filter(juego -> encajaConTiempo(juego, tiempo))
                .map(juego -> new CandidatoLocal(juego, false, null, null))
                .toList();

        if (!geminiService.isConfigured()) {
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está configurado; se muestran recomendaciones locales.", "local");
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
            return new RecomendacionResponse(recomendaciones, null, "gemini");
        } catch (ApiException e) {
            throw e;
        } catch (GeminiService.GeminiException | RestClientException e) {
            String causa = e instanceof RestClientResponseException responseException
                    ? "HTTP " + responseException.getStatusCode()
                    : e.getClass().getSimpleName();
            log.warn("Gemini no pudo generar recomendaciones; se usará la selección local ({})", causa);
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está disponible; se muestran recomendaciones locales.", "local");
        }
    }

    private List<Map<String, Object>> recomendacionesLocales(
            List<CandidatoLocal> pendientes, List<CandidatoLocal> noEnBiblioteca,
            int tiempo, RecomendacionRequest req) {
        List<Map<String, Object>> out = new ArrayList<>();
        Comparator<CandidatoLocal> orden = Comparator
                .comparingDouble((CandidatoLocal candidato) -> puntuacionLocal(candidato, tiempo, req))
                .reversed();
        List<CandidatoLocal> pendientesOrdenados = pendientes.stream().sorted(orden).toList();
        List<CandidatoLocal> catalogoOrdenado = noEnBiblioteca.stream().sorted(orden).toList();
        int pendientesIncluidos = 0;
        for (CandidatoLocal candidato : pendientesOrdenados) {
            if (pendientesIncluidos >= MAX_EN_BIBLIOTECA || out.size() >= MAX_RECOMENDACIONES) break;
            out.add(recomendacion(candidato, tiempo, req));
            pendientesIncluidos++;
        }

        for (CandidatoLocal candidato : catalogoOrdenado) {
            if (out.size() >= MAX_RECOMENDACIONES) break;
            out.add(recomendacion(candidato, tiempo, req));
        }

        for (int i = pendientesIncluidos; i < pendientesOrdenados.size()
                && out.size() < MAX_RECOMENDACIONES; i++) {
            out.add(recomendacion(pendientesOrdenados.get(i), tiempo, req));
        }

        return out;
    }

    private double puntuacionLocal(CandidatoLocal candidato, int tiempo, RecomendacionRequest req) {
        double puntuacion = 0;
        if (candidato.enBiblioteca()) {
            puntuacion += "jugando".equals(candidato.estado()) ? 45 : 40;
            if (candidato.notaPersonal() != null) puntuacion += candidato.notaPersonal() * 2;
        }
        Double notaIgdb = candidato.juego().getNotaIgdb();
        if (notaIgdb != null) puntuacion += (notaIgdb > 10 ? notaIgdb / 10 : notaIgdb);

        Integer duracion = candidato.juego().getDuracionMinutos();
        if (duracion != null) {
            puntuacion += 10.0 * (1.0 - (double) (tiempo - duracion) / tiempo);
        } else {
            puntuacion += 2;
        }

        String animo = req.getAnimo() == null ? "" : req.getAnimo().toLowerCase(Locale.ROOT).trim();
        if (!animo.isEmpty()) {
            String textoJuego = ((candidato.juego().getNombre() == null ? "" : candidato.juego().getNombre())
                    + " " + (candidato.juego().getResumen() == null ? "" : candidato.juego().getResumen()))
                    .toLowerCase(Locale.ROOT);
            if (textoJuego.contains(animo)) puntuacion += 12;
            for (String palabra : animo.split("\\s+")) {
                if (palabra.length() >= 4 && textoJuego.contains(palabra)) puntuacion += 4;
            }
            if (coincideAnimo(animo, textoJuego)) puntuacion += 6;
        }
        return puntuacion;
    }

    private boolean coincideAnimo(String animo, String textoJuego) {
        Map<String, List<String>> afinidades = Map.of(
                "relajad", List.of("cozy", "tranquil", "farm", "puzzle", "stardew", "animal crossing"),
                "intens", List.of("action", "combat", "shooter", "souls", "doom"),
                "miedo", List.of("horror", "terror", "survival", "resident evil"),
                "explor", List.of("adventure", "open world", "exploration", "journey"),
                "historia", List.of("story", "narrative", "rpg", "disco elysium")
        );
        return afinidades.entrySet().stream()
                .filter(entry -> animo.contains(entry.getKey()))
                .flatMap(entry -> entry.getValue().stream())
                .anyMatch(textoJuego::contains);
    }

    private List<GeminiService.Candidato> crearCandidatos(
            List<CandidatoLocal> pendientes, List<CandidatoLocal> noEnBiblioteca) {
        List<GeminiService.Candidato> candidatos = new ArrayList<>();
        for (CandidatoLocal candidato : pendientes) {
            if (candidatos.size() >= MAX_CANDIDATOS_PENDIENTES_GEMINI) break;
            candidatos.add(candidato(candidato.juego(), true));
        }
        for (CandidatoLocal candidato : noEnBiblioteca) {
            if (candidatos.size() >= MAX_CANDIDATOS_PENDIENTES_GEMINI
                    + MAX_CANDIDATOS_CATALOGO_GEMINI) break;
            candidatos.add(candidato(candidato.juego(), false));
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

    private Map<String, Object> recomendacion(CandidatoLocal candidato, int tiempo, RecomendacionRequest req) {
        String estado = "jugando".equals(candidato.estado()) ? "jugando" : "pendiente";
        String motivo = (candidato.enBiblioteca()
                ? "Está " + estado + " en tu biblioteca"
                : "Aún no está en tu biblioteca y pertenece al catálogo")
                + " y encaja con " + tiempo + " minutos"
                + (candidato.notaPersonal() == null ? ""
                : "; tu nota es " + candidato.notaPersonal() + "/10")
                + (candidato.juego().getNotaIgdb() == null ? ""
                : "; nota IGDB " + candidato.juego().getNotaIgdb())
                + (req.getAnimo() == null || req.getAnimo().isBlank()
                ? "" : " y ánimo \"" + req.getAnimo() + "\"")
                + (req.getPlataforma() == null || req.getPlataforma().isBlank()
                ? "" : " en " + req.getPlataforma());
        return Map.of("juego", candidato.juego(), "motivo", motivo,
                "enBiblioteca", candidato.enBiblioteca());
    }

    private record CandidatoLocal(Juego juego, boolean enBiblioteca, String estado, Double notaPersonal) {
    }
}
