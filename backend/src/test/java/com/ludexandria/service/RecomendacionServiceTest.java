package com.ludexandria.service;

import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.dto.RecomendacionRequest;
import com.ludexandria.dto.RecomendacionResponse;
import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class RecomendacionServiceTest {

    @Test
    void combinarPendientesConJuegosDelCatalogoQueNoEstanEnLaBiblioteca() {
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaService bibliotecaService = mock(BibliotecaService.class);
        GeminiService geminiService = mock(GeminiService.class);
        when(bibliotecaDao.findByUsuario(7L, "pendiente")).thenReturn(List.of(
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
                bibliotecaDao, juegoDao, bibliotecaService, geminiService);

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
        Juego pendiente = juego(1L, "Hades");
        Juego recomendado = juego(5L, "Hollow Knight");
        when(bibliotecaDao.findByUsuario(7L, "pendiente")).thenReturn(List.of(item(1L, "Hades")));
        when(juegoDao.findNotInLibrary(7L, 100)).thenReturn(List.of(recomendado));
        when(geminiService.isConfigured()).thenReturn(true);
        when(geminiService.recomendar(anyList(), eq(60), eq("PC"), eq("relajado")))
                .thenReturn(List.of(new GeminiService.Seleccion(1L, "Explora a tu ritmo.")));
        when(juegoDao.findById(1L)).thenReturn(Optional.of(pendiente));
        when(juegoDao.findById(5L)).thenReturn(Optional.of(recomendado));
        RecomendacionService service = new RecomendacionService(
                bibliotecaDao, juegoDao, bibliotecaService, geminiService);
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("PC");
        request.setAnimo("relajado");

        RecomendacionResponse response = service.recomendar(7L, request);

        assertNull(response.advertencia());
        assertEquals(2, response.recomendaciones().size());
        assertFalse((Boolean) response.recomendaciones().get(1).get("enBiblioteca"));
        assertEquals("Hollow Knight", ((Juego) response.recomendaciones().get(1).get("juego")).getNombre());
        verify(geminiService).recomendar(argThat(candidates ->
                        candidates.size() == 2
                                && candidates.stream().anyMatch(GeminiService.Candidato::enBiblioteca)
                                && candidates.stream().anyMatch(candidato -> !candidato.enBiblioteca())),
                eq(60), eq("PC"), eq("relajado"));
    }

    private BibliotecaItem item(Long idJuego, String nombre) {
        BibliotecaItem item = new BibliotecaItem();
        item.setIdJuego(idJuego);
        item.setJuego(juego(idJuego, nombre));
        return item;
    }

    private Juego juego(Long id, String nombre) {
        Juego juego = new Juego();
        juego.setId(id);
        juego.setNombre(nombre);
        return juego;
    }
}
