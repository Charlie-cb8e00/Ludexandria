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
import java.util.Map;
import java.util.Set;
import java.text.Normalizer;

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
    private static final Map<String, List<String>> ETIQUETAS_POR_ANIMO = Map.ofEntries(
            Map.entry("relajado y acogedor",
                    List.of("cozy", "casual", "puzzle", "simulator", "life simulation", "farming")),
            Map.entry("tranquilo y contemplativo", List.of("puzzle", "visual novel", "point-and-click")),
            Map.entry("alegre y optimista", List.of("comedy", "party", "music", "casual")),
            Map.entry("intenso y lleno de accion", List.of("action", "shooter", "fighting", "racing")),
            Map.entry("desafiante y dificil", List.of("soulslike", "roguelike", "strategy", "platform", "puzzle")),
            Map.entry("competitivo y emocionante", List.of("multiplayer", "moba", "sports", "fighting", "racing")),
            Map.entry("caotico y divertido",
                    List.of("arcade", "party", "party game", "comedy", "funny", "multiplayer")),
            Map.entry("corto y ligero", List.of("arcade", "casual", "puzzle")),
            Map.entry("con humor", List.of("comedy", "party")),
            Map.entry("nostalgico", List.of("retro", "arcade", "platform")),
            Map.entry("misterioso y de suspense", List.of("mystery", "thriller", "horror")),
            Map.entry("aterrador", List.of("horror", "survival", "thriller")),
            Map.entry("emotivo", List.of("drama", "visual novel", "romance", "narrative")),
            Map.entry("inspirador", List.of("adventure", "fantasy", "science fiction")),
            Map.entry("tenso y de supervivencia", List.of("survival", "horror", "thriller")),
            Map.entry("magico y fantastico", List.of("fantasy", "rpg")),
            Map.entry("ciencia ficcion", List.of("science fiction", "sci-fi", "space")),
            Map.entry("explorar y descubrir", List.of("adventure", "open world", "exploration")),
            Map.entry("sumergirme en una buena historia",
                    List.of("narrative", "story-rich", "rpg", "visual novel", "adventure")),
            Map.entry("resolver puzles y usar la logica", List.of("puzzle", "strategy")),
            Map.entry("planear estrategias", List.of("strategy", "tactical", "turn-based", "4x")),
            Map.entry("crear y construir", List.of("sandbox", "simulation", "building", "management")),
            Map.entry("jugar en equipo o cooperar", List.of("co-operative", "cooperative", "multiplayer")),
            Map.entry("jugar en solitario", List.of("single player")),
            Map.entry("competir con otras personas", List.of("multiplayer", "competitive", "sports", "racing")),
            Map.entry("disfrutar de musica y ritmo", List.of("music", "rhythm")),
            Map.entry("perderme en un mundo abierto", List.of("open world", "sandbox", "adventure"))
    );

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
        juegoDao.cargarMetadatos(biblioteca.stream().map(BibliotecaItem::getJuego).toList());
        List<CandidatoLocal> pendientesConTiempo = biblioteca.stream()
                .filter(item -> ESTADOS_RECOMENDABLES.contains(item.getEstado()))
                .filter(item -> encajaConTiempo(item.getJuego(), tiempo))
                .map(item -> new CandidatoLocal(item.getJuego(), true, item.getEstado(), item.getNotaPersonal()))
                .toList();
        List<CandidatoLocal> pendientesValidos = pendientesConTiempo.stream()
                .filter(candidato -> cumplePreferencias(candidato.juego(), req))
                .toList();
        List<CandidatoLocal> catalogo = juegoDao.findNotInLibrary(idUsuario, CATALOGO_LIMIT).stream()
                .filter(juego -> encajaConTiempo(juego, tiempo))
                .map(juego -> new CandidatoLocal(juego, false, null, null))
                .toList();
        List<CandidatoLocal> noEnBiblioteca = catalogo.stream()
                .filter(candidato -> cumplePreferencias(candidato.juego(), req))
                .toList();

        if (pendientesValidos.isEmpty() && noEnBiblioteca.isEmpty()) {
            boolean faltanMetadatos = catalogo.stream().anyMatch(candidato ->
                    faltanMetadatos(candidato.juego(), req))
                    || pendientesConTiempo.stream().map(CandidatoLocal::juego)
                    .anyMatch(juego -> faltanMetadatos(juego, req));
<<<<<<< HEAD
            String aviso = "No hay juegos disponibles que cumplan todos los filtros elegidos.";
            if (faltanMetadatos) {
                aviso = "Faltan metadatos de plataforma o género para comprobar esos filtros. ";
                if (!geminiService.isConfigured()) {
                    aviso += "Configura GEMINI_API_KEY para intentar completarlos automáticamente.";
                } else if (advertenciaMetadatos != null) {
                    aviso += advertenciaMetadatos;
                } else {
                    aviso += "Gemini no pudo verificar los datos de estos juegos; prueba Steam o quita un filtro.";
                }
            }
=======
            String aviso = faltanMetadatos
                    ? "Faltan metadatos de plataforma o género para comprobar esos filtros. "
                    + "Configura RAWG_API_KEY y vuelve a buscar esos juegos."
                    : "No hay juegos disponibles que cumplan todos los filtros elegidos.";
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
            return new RecomendacionResponse(List.of(), aviso, "local");
        }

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
<<<<<<< HEAD
            String causa = diagnosticoGemini(e);
            log.warn("Gemini no pudo generar recomendaciones; se usará la selección local ({})", causa);
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está disponible: " + causa + "; se muestran recomendaciones locales.", "local");
        }
    }

    private String diagnosticoGemini(Exception error) {
        if (error instanceof RestClientResponseException responseException) {
            int status = responseException.getStatusCode().value();
            String motivo = switch (status) {
                case 400 -> "petición rechazada; revisa el modelo y la clave";
                case 401, 403 -> "la clave o sus permisos fueron rechazados";
                case 404 -> "el modelo solicitado no está disponible";
                case 429 -> "se alcanzó la cuota o el límite de solicitudes de Gemini";
                default -> "la API respondió con un error";
            };
            return motivo + " (HTTP " + status + ")";
        }
        if (error instanceof GeminiService.GeminiException geminiException) {
            return geminiException.getMessage();
        }
        if (error instanceof org.springframework.web.client.ResourceAccessException) {
            return "no se pudo conectar con la API de Gemini";
        }
        return error.getClass().getSimpleName();
    }

    private void agregarSiFaltanMetadatos(Map<Long, Juego> juegos, Juego juego, RecomendacionRequest req) {
        if (juego != null && juego.getId() != null && faltanMetadatos(juego, req)) {
            juegos.putIfAbsent(juego.getId(), juego);
        }
    }

    private String completarMetadatos(Long idUsuario, List<Juego> incompletos) {
        if (incompletos.isEmpty() || !geminiService.isConfigured()) return null;

        int tokensUsados = consumoIaDao.bloquearYConsultarTokensHoy(idUsuario);
        if (tokensUsados >= limiteTokensDiario) {
            return "Se alcanzó el límite diario de Gemini; prueba de nuevo mañana o quita un filtro.";
        }

        try {
            List<GeminiService.JuegoParaEnriquecer> juegos = incompletos.stream()
                    .map(juego -> new GeminiService.JuegoParaEnriquecer(juego.getId(), juego.getNombre()))
                    .toList();
            GeminiService.Enriquecimiento enriquecimiento = geminiService.completarMetadatos(juegos);
            consumoIaDao.registrarUso(idUsuario, enriquecimiento.tokens());

            Map<Long, GeminiService.MetadatosJuego> metadatos = new LinkedHashMap<>();
            enriquecimiento.juegos().forEach(item -> metadatos.put(item.juegoId(), item));
            for (Juego juego : incompletos) {
                GeminiService.MetadatosJuego datos = metadatos.get(juego.getId());
                if (datos == null) continue;

                boolean actualizado = false;
                if (juego.getPlataformas().isEmpty() && !datos.plataformas().isEmpty()) {
                    juego.setPlataformas(datos.plataformas());
                    actualizado = true;
                }
                if (juego.getEtiquetas().isEmpty() && !datos.generos().isEmpty()) {
                    juego.setEtiquetas(datos.generos());
                    actualizado = true;
                }
                if (actualizado) {
                    juego.setUltimaActualizacion(java.time.Instant.now());
                    juegoDao.saveOrUpdate(juego);
                }
            }

            if (enriquecimiento.tokens() > limiteTokensDiario - tokensUsados) {
                return "La petición alcanzó el límite diario de Gemini; prueba de nuevo mañana o quita un filtro.";
            }
            return null;
        } catch (GeminiService.GeminiException | RestClientException e) {
            String causa = e instanceof RestClientResponseException responseException
                    ? "HTTP " + responseException.getStatusCode()
                    : e.getClass().getSimpleName();
            log.warn("Gemini no pudo completar metadatos de juegos ({})", causa);
            return "Gemini no pudo completar los metadatos ahora; prueba de nuevo o quita un filtro.";
=======
            String causa = e instanceof RestClientResponseException responseException
                    ? "HTTP " + responseException.getStatusCode()
                    : e.getClass().getSimpleName();
            log.warn("Gemini no pudo generar recomendaciones; se usará la selección local ({})", causa);
            return new RecomendacionResponse(
                    recomendacionesLocales(pendientesValidos, noEnBiblioteca, tiempo, req),
                    "Gemini no está disponible; se muestran recomendaciones locales.", "local");
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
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

        String animo = req.getAnimo() == null ? "" : req.getAnimo().trim();
        if (!animo.isEmpty()) {
            String textoJuego = ((candidato.juego().getNombre() == null ? "" : candidato.juego().getNombre())
                    + " " + (candidato.juego().getResumen() == null ? "" : candidato.juego().getResumen()))
                    .toLowerCase(java.util.Locale.ROOT);
            if (textoJuego.contains(animo.toLowerCase(java.util.Locale.ROOT))) puntuacion += 12;
            if (coincideAnimo(animo, candidato.juego().getEtiquetas())) puntuacion += 10;
        }
        return puntuacion;
    }

    private boolean cumplePreferencias(Juego juego, RecomendacionRequest req) {
        return coincidePlataforma(req.getPlataforma(), juego.getPlataformas())
                && (req.getAnimo() == null || req.getAnimo().isBlank()
                || coincideAnimo(req.getAnimo(), juego.getEtiquetas()));
    }

    private boolean faltanMetadatos(Juego juego, RecomendacionRequest req) {
        return juego != null
                && ((!vacio(req.getPlataforma()) && juego.getPlataformas().isEmpty())
                || (!vacio(req.getAnimo()) && juego.getEtiquetas().isEmpty()));
    }

    private boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private boolean coincidePlataforma(String seleccionada, List<String> plataformas) {
        if (vacio(seleccionada)) return true;
        if (plataformas == null || plataformas.isEmpty()) return false;
        String buscada = normalizar(seleccionada);
        if (buscada.equals("pc")) {
            return plataformas.stream().map(this::normalizar).anyMatch(nombre -> nombre.startsWith("pc"));
        }
        if (buscada.equals("macos")) {
            return plataformas.stream().map(this::normalizar).anyMatch(nombre -> nombre.contains("mac"));
        }
        if (buscada.equals("linux")) {
            return plataformas.stream().map(this::normalizar).anyMatch(nombre -> nombre.contains("linux"));
        }
        if (buscada.equals("playstation")) {
            return plataformas.stream().map(this::normalizar)
                    .anyMatch(nombre -> nombre.equals("playstation") || nombre.equals("playstation1")
                            || nombre.equals("playstationps1"));
        }
        if (buscada.equals("snes")) {
            return plataformas.stream().map(this::normalizar)
                    .anyMatch(nombre -> nombre.equals("snes") || nombre.contains("supernintendo"));
        }
        if (buscada.equals("nes")) {
            return plataformas.stream().map(this::normalizar)
                    .anyMatch(nombre -> nombre.equals("nes") || nombre.contains("nintendoentertainmentsystem"));
        }
        if (buscada.equals("psvr2")) {
            return plataformas.stream().map(this::normalizar).anyMatch(nombre -> nombre.contains("playstationvr2"));
        }
        if (buscada.equals("metaquest")) {
            return plataformas.stream().map(this::normalizar)
                    .anyMatch(nombre -> nombre.contains("metaquest") || nombre.contains("oculusquest"));
        }
        if (buscada.equals("realidadvirtual")) {
            return plataformas.stream().map(this::normalizar)
                    .anyMatch(nombre -> nombre.contains("vr") || nombre.contains("virtualreality")
                            || nombre.contains("quest"));
        }
        String plataformaBuscada = buscada;
        return plataformas.stream().map(this::normalizar)
                .anyMatch(nombre -> nombre.equals(plataformaBuscada));
    }

    private boolean coincideAnimo(String animo, List<String> etiquetas) {
        List<String> compatibles = ETIQUETAS_POR_ANIMO.entrySet().stream()
                .filter(entry -> normalizar(entry.getKey()).equals(normalizar(animo)))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        if (compatibles == null || etiquetas == null || etiquetas.isEmpty()) return false;
        return etiquetas.stream()
                .map(this::normalizar)
                .anyMatch(etiqueta -> compatibles.stream().map(this::normalizar)
                        .anyMatch(etiqueta::contains));
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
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
                juego.getNotaIgdb(), enBiblioteca, juego.getPlataformas(), juego.getEtiquetas());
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
                : "; valoración del catálogo " + candidato.juego().getNotaIgdb())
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
