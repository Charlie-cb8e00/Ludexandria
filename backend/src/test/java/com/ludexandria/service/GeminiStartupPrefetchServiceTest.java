package com.ludexandria.service;

import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class GeminiStartupPrefetchServiceTest {

    @Test
    void precargaComoMaximoDosLotesDeCuarentaSinSobrescribirMetadatosExistentes() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        List<Juego> juegos = IntStream.rangeClosed(1, 80)
                .mapToObj(id -> juego((long) id))
                .toList();
        juegos.get(0).setPlataformas(List.of("PC"));
        List<Integer> tamañosLote = new ArrayList<>();
        when(geminiService.isConfigured()).thenReturn(true);
        when(juegoDao.findMissingMetadata(80)).thenReturn(juegos);
        when(geminiService.completarMetadatos(anyList())).thenAnswer(invocation -> {
            List<GeminiService.JuegoParaEnriquecer> lote = invocation.getArgument(0);
            tamañosLote.add(lote.size());
            return new GeminiService.Enriquecimiento(
                    lote.stream()
                            .map(item -> new GeminiService.MetadatosJuego(
                                    item.juegoId(), List.of("Nintendo Switch"), List.of("Action")))
                            .toList(),
                    100);
        });

        new GeminiStartupPrefetchService(juegoDao, geminiService).precargarMetadatos();

        verify(geminiService, times(2)).completarMetadatos(anyList());
        assertEquals(List.of(40, 40), tamañosLote);
        verify(juegoDao).actualizarMetadatos(1L, List.of(), List.of("Action"));
        verify(juegoDao, times(80)).actualizarMetadatos(anyLong(), anyList(), anyList());
    }

    @Test
    void noConsultaCatalogoSiNoHayProveedorDeIaConfigurado() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        when(geminiService.isConfigured()).thenReturn(false);

        new GeminiStartupPrefetchService(juegoDao, geminiService).precargarMetadatos();

        verifyNoInteractions(juegoDao);
        verify(geminiService).isConfigured();
        verifyNoMoreInteractions(geminiService);
    }

    private Juego juego(Long id) {
        Juego juego = new Juego();
        juego.setId(id);
        juego.setNombre("Juego " + id);
        return juego;
    }
}
