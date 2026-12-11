package com.ludexandria.service;

import com.ludexandria.dao.ConsumoIaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class JuegoServiceTest {

    @Test
    void buscarCombinaLosResultadosDeGeminiSteamYLaCache() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        SteamService steamService = mock(SteamService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        Juego generado = juego(1L, "Hades");
        generado.setPlataformas(List.of("PC"));
        generado.setEtiquetas(List.of("Roguelike"));
        Juego steam = juego(2L, "Hades II");
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.buscarJuegos("Hades", 20)).thenReturn(new GeminiService.Busqueda(
                List.of(new GeminiService.JuegoGenerado(
                        "Hades", List.of("PC"), List.of("Roguelike"))), 35));
        when(juegoDao.saveOrUpdate(any(Juego.class))).thenReturn(generado);
        when(steamService.buscar("Hades", 20)).thenReturn(new ProviderSearchResult(List.of(steam), null));
        when(juegoDao.search("Hades", 20, 0)).thenReturn(List.of(generado, steam));
        when(juegoDao.countSearch("Hades")).thenReturn(2L);
        JuegoService service = service(juegoDao, geminiService, steamService, consumoIaDao);

        var response = service.buscarCatalogo(7L, "Hades", 0, 20);

        assertEquals(List.of(generado, steam), response.juegos());
        assertTrue(response.advertencias().isEmpty());
        verify(juegoDao).saveOrUpdate(argThat(juego ->
                juego.getNombre().equals("Hades")
                        && juego.getPlataformas().equals(List.of("PC"))
                        && juego.getEtiquetas().equals(List.of("Roguelike"))));
        verify(consumoIaDao).registrarUso(7L, 35);
    }

    @Test
    void continuaConSteamYCacheSiGeminiNoEstaDisponible() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        SteamService steamService = mock(SteamService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(0);
        when(geminiService.buscarJuegos("Hades", 20))
                .thenThrow(new RestClientException("Gemini unavailable"));
        when(steamService.buscar("Hades", 20)).thenReturn(
                new ProviderSearchResult(List.of(), "No se pudo conectar con Steam."));
        when(juegoDao.search("Hades", 20, 0)).thenReturn(List.of());
        when(juegoDao.countSearch("Hades")).thenReturn(0L);
        JuegoService service = service(juegoDao, geminiService, steamService, consumoIaDao);

        var response = service.buscarCatalogo(7L, "Hades", 0, 20);

        assertEquals(List.of(
                "La IA no está disponible; se muestran Steam y el catálogo local.",
                "No se pudo conectar con Steam."
        ), response.advertencias());
        verify(consumoIaDao, never()).registrarUso(anyLong(), anyInt());
    }

    @Test
    void respetaElLimiteDiarioYContinuaConLasOtrasFuentes() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        SteamService steamService = mock(SteamService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(geminiService.isConfigured()).thenReturn(true);
        when(consumoIaDao.bloquearYConsultarTokensHoy(7L)).thenReturn(20_000);
        when(steamService.buscar("Hades", 20)).thenReturn(ProviderSearchResult.sinResultados());
        when(juegoDao.search("Hades", 20, 0)).thenReturn(List.of());
        when(juegoDao.countSearch("Hades")).thenReturn(0L);
        JuegoService service = service(juegoDao, geminiService, steamService, consumoIaDao);

        var response = service.buscarCatalogo(7L, "Hades", 0, 20);

        assertEquals(1, response.advertencias().size());
        assertTrue(response.advertencias().get(0).contains("límite diario de IA"));
        verify(geminiService, never()).buscarJuegos(anyString(), anyInt());
    }

    @Test
    void lasPaginasSiguientesConsultanLaCacheSinVolverALlamarALosProveedores() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        SteamService steamService = mock(SteamService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        JuegoService service = service(juegoDao, geminiService, steamService, consumoIaDao);
        Juego juego = juego(21L, "Hades II");
        when(juegoDao.search("Hades", 20, 20)).thenReturn(List.of(juego));
        when(juegoDao.countSearch("Hades")).thenReturn(21L);

        var response = service.buscarCatalogo(7L, "Hades", 1, 20);

        assertEquals(List.of(juego), response.juegos());
        assertEquals(1, response.page());
        assertEquals(2, response.totalPages());
        assertFalse(response.hasNext());
        verifyNoInteractions(geminiService, steamService, consumoIaDao);
    }

    @Test
    void indicaSiGeminiEstaConfiguradoComoFuenteDelCatalogo() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        GeminiService geminiService = mock(GeminiService.class);
        SteamService steamService = mock(SteamService.class);
        ConsumoIaDao consumoIaDao = mock(ConsumoIaDao.class);
        when(geminiService.isGeminiConfigured()).thenReturn(true);
        when(geminiService.isVercelConfigured()).thenReturn(false);
        JuegoService service = service(juegoDao, geminiService, steamService, consumoIaDao);

        assertEquals(Map.of("steam", true, "gemini", true, "vercel", false), service.fuentes());
    }

    private JuegoService service(
            JuegoDao juegoDao, GeminiService geminiService, SteamService steamService,
            ConsumoIaDao consumoIaDao) {
        return new JuegoService(juegoDao, geminiService, steamService, consumoIaDao, 20_000);
    }

    private Juego juego(Long id, String nombre) {
        Juego juego = new Juego();
        juego.setId(id);
        juego.setNombre(nombre);
        return juego;
    }
}
