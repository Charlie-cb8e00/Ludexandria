package com.ludexandria.service;

import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.ConsumoIaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.dto.RecomendacionRequest;
import com.ludexandria.dto.RecomendacionResponse;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class RecomendacionServiceTest {

    @Test
    void combinarPendientesConJuegosDelCatalogoQueNoEstanEnLaBiblioteca() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of(
                item(1L, "Hades"),
                item(2L, "Celeste"),
                item(3L, "Dead Cells")
        ));
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(
                juego(4L, "Stardew Valley"),
                juego(5L, "Hollow Knight"),
                juego(6L, "Balatro")
        ));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);

        RecomendacionResponse response =
                service.recomendar(7L, new RecomendacionRequest());

        List<Map<String, Object>> recomendaciones = response.recomendaciones();
        assertEquals(5, recomendaciones.size());
        assertEquals("Gemini no está configurado; se muestran recomendaciones locales.",
                response.advertencia());
        assertEquals(2, recomendaciones.stream()
                .filter(recomendacion -> Boolean.TRUE.equals(recomendacion.get("enBiblioteca"))).count());
        assertEquals(3, recomendaciones.stream()
                .filter(recomendacion -> Boolean.FALSE.equals(recomendacion.get("enBiblioteca"))).count());
        verify(bibliotecaService).asegurarCatalogoPopular();
        verify(juegoDao).findNotInLibrary(7L, 100);
    }

    @Test
    void usaLasSeleccionesDeGeminiPeroResuelveLosJuegosDesdeElCatalogoLocal() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        Juego pendiente = juego(1L, "Hades");
        Juego recomendado = juego(5L, "Hollow Knight");
        pendiente.setPlataformas(List.of("PC (Microsoft Windows)"));
        pendiente.setEtiquetas(List.of("Puzzle", "Casual"));
        recomendado.setPlataformas(List.of("PC (Microsoft Windows)"));
        recomendado.setEtiquetas(List.of("Puzzle", "Casual"));
        BibliotecaItem bibliotecaPendiente = item(1L, "Hades");
        bibliotecaPendiente.setJuego(pendiente);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of(bibliotecaPendiente));
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(recomendado));
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.recomendar(
                anyList(), eq(60), eq("PC"), eq("Relajado y acogedor")))
                .thenReturn(new GeminiService.Resultado(
                        List.of(new GeminiService.Seleccion(1L, "Explora a tu ritmo.")),
                        "{\"plataforma\":\"PC\"}", "[{\"juegoId\":1}]", 34));
        when(juegoDao.findById(1L)).thenReturn(Optional.of(pendiente));
        when(juegoDao.findById(5L)).thenReturn(Optional.of(recomendado));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("PC");
        request.setAnimo("Relajado y acogedor");

        RecomendacionResponse response = service.recomendar(7L, request);

        assertNull(response.advertencia());
        assertEquals(2, response.recomendaciones().size());
        assertFalse((Boolean) response.recomendaciones().get(1).get("enBiblioteca"));
        assertEquals("Hollow Knight", ((Juego) response.recomendaciones().get(1).get("juego")).getNombre());
        verify(consumoIaDao).registrarRecomendacion(
                7L, "{\"plataforma\":\"PC\"}", "[{\"juegoId\":1}]", 34);
        verify(geminiService).recomendar(argThat(candidates ->
                        candidates.size() == 2
                                && candidates.stream().anyMatch(GeminiService.Candidato::enBiblioteca)
                                && candidates.stream().anyMatch(candidato -> !candidato.enBiblioteca())),
                eq(60), eq("PC"), eq("Relajado y acogedor"));
    }

    @Test
    void aplicaPlataformaYAnimoComoFiltrosEnModoLocal() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        Juego compatible = juego(1L, "Juego compatible");
        compatible.setPlataformas(List.of("PlayStation 3"));
        compatible.setEtiquetas(List.of("Party"));
        Juego otraPlataforma = juego(2L, "Otra plataforma");
        otraPlataforma.setPlataformas(List.of("PC (Microsoft Windows)"));
        otraPlataforma.setEtiquetas(List.of("Party"));
        Juego otroAnimo = juego(3L, "Otro ánimo");
        otroAnimo.setPlataformas(List.of("PlayStation 3"));
        otroAnimo.setEtiquetas(List.of("Horror"));
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(juegoDao.findNotInLibrary(7L, 100))
                .thenReturn(List.of(compatible, otraPlataforma, otroAnimo));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("PlayStation 3");
        request.setAnimo("Caótico y divertido");

        RecomendacionResponse response = service.recomendar(7L, request);

        assertEquals(List.of(1L), response.recomendaciones().stream()
                .map(item -> ((Juego) item.get("juego")).getId()).toList());
        assertEquals("local", response.fuente());
    }

    @Test
    void noRecomiendaCandidatosSinMetadatosCuandoSeSolicitaUnaPlataforma() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(juego(1L, "Sin plataforma")));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("PlayStation 3");

        RecomendacionResponse response = service.recomendar(7L, request);

        assertEquals(List.of(), response.recomendaciones());
        assertEquals("Faltan metadatos de plataforma o género para comprobar esos filtros. "
<<<<<<< HEAD
                + "Configura GEMINI_API_KEY para intentar completarlos automáticamente.", response.advertencia());
=======
                + "Configura RAWG_API_KEY y vuelve a buscar esos juegos.", response.advertencia());
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
        verify(geminiService, never()).recomendar(anyList(), anyInt(), any(), any());
    }

    @Test
<<<<<<< HEAD
    void completaMetadatosAntesDeAplicarFiltrosDeRecomendacion() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        Juego candidato = juego(5L, "Hollow Knight");
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(candidato));
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.completarMetadatos(List.of(
                new GeminiService.JuegoParaEnriquecer(5L, "Hollow Knight"))))
                .thenReturn(new GeminiService.Enriquecimiento(
                        List.of(new GeminiService.MetadatosJuego(
                                5L, List.of("PlayStation 5"), List.of("Metroidvania"))),
                        40));
        when(geminiService.recomendar(anyList(), eq(60), eq("PlayStation 5"), any()))
                .thenReturn(new GeminiService.Resultado(
                        List.of(new GeminiService.Seleccion(5L, "Explora su mundo.")),
                        "peticion", "respuesta", 30));
        when(juegoDao.findById(5L)).thenReturn(Optional.of(candidato));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("PlayStation 5");

        RecomendacionResponse response = service.recomendar(7L, request);

        assertNull(response.advertencia());
        assertEquals("gemini", response.fuente());
        assertEquals(1, response.recomendaciones().size());
        assertEquals(List.of("PlayStation 5"), candidato.getPlataformas());
        assertEquals(List.of("Metroidvania"), candidato.getEtiquetas());
        verify(juegoDao).saveOrUpdate(candidato);
        verify(consumoIaDao).registrarUso(7L, 40);
    }

    @Test
=======
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
    void rechazaCon429CuandoSeAgotaElLimiteDiario() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(juego(5L, "Hollow Knight")));
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(20_000);
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);

        ApiException error = assertThrows(ApiException.class,
                () -> service.recomendar(7L, new RecomendacionRequest()));

        assertEquals(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, error.getStatus());
        verify(geminiService, never()).recomendar(anyList(), anyInt(), any(), any());
    }

    @Test
    void usaFallbackLocalSiGeminiDevuelveUnIdAjenoAlCatalogoPermitido() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of(item(1L, "Hades")));
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(juego(2L, "Celeste")));
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.recomendar(anyList(), anyInt(), any(), any()))
                .thenReturn(new GeminiService.Resultado(
                        List.of(new GeminiService.Seleccion(999L, "No válido")),
                        "request", "response", 10));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);

        RecomendacionResponse response = service.recomendar(7L, new RecomendacionRequest());

        assertEquals("local", response.fuente());
        assertEquals(List.of(1L, 2L), response.recomendaciones().stream()
                .map(item -> ((Juego) item.get("juego")).getId()).toList());
    }

    @Test
<<<<<<< HEAD
<<<<<<< HEAD
    void explicaSiLaClaveDeGeminiEsRechazada() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(juego(2L, "Celeste")));
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.recomendar(anyList(), anyInt(), any(), any()))
                .thenThrow(new HttpClientErrorException(HttpStatus.UNAUTHORIZED));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);

        RecomendacionResponse response = service.recomendar(7L, new RecomendacionRequest());

        assertEquals("Gemini no está disponible: la clave o sus permisos fueron rechazados (HTTP 401); "
                + "se muestran recomendaciones locales.", response.advertencia());
        assertEquals("local", response.fuente());
    }

    @Test
=======
>>>>>>> parent of 2f00c16 (Merge branch 'master' of https://github.com/Charlie-cb8e00/Ludexandria)
=======
>>>>>>> parent of 7ee2f0b (Aclara errores al fallar Gemini)
    void incluyeJuegosJugandoYPriorizaLaNotaPersonalEnElFallbackLocal() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        BibliotecaItem playing = item(1L, "En curso");
        playing.setEstado("jugando");
        playing.setNotaPersonal(8.0);
        BibliotecaItem pending = item(2L, "Pendiente");
        pending.setNotaPersonal(6.0);
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of(pending, playing));
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of());
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService, consumoIaDao, 20_000);

        RecomendacionResponse response = service.recomendar(7L, new RecomendacionRequest());

        assertEquals(2, response.recomendaciones().size());
        assertEquals("En curso",
                ((Juego) response.recomendaciones().get(0).get("juego")).getNombre());
        assertEquals("local", response.fuente());
    }

    private BibliotecaItem item(Long idJuego, String nombre) {
        BibliotecaItem item = new BibliotecaItem();
        item.setIdJuego(idJuego);
        item.setJuego(juego(idJuego, nombre));
        item.setEstado("pendiente");
        return item;
    }

    private Juego juego(Long id, String nombre) {
        Juego juego = new Juego();
        juego.setId(id);
        juego.setNombre(nombre);
        return juego;
    }
}
