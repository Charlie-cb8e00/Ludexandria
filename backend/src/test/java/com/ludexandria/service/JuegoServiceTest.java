package com.ludexandria.service;

import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

class JuegoServiceTest {

    @Test
    void buscarConsultaFuentesYDevuelveLaPaginaDeLaCache() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RawgService rawgService = mock(RawgService.class);
        SteamService steamService = mock(SteamService.class);
        JuegoService service = new JuegoService(juegoDao, rawgService, steamService);

        Juego rawg = juego(1L, "Hades");
        Juego steam = juego(2L, "Hades II");
        when(rawgService.buscar("Hades", 20)).thenReturn(new ProviderSearchResult(List.of(rawg), null));
        when(steamService.buscar("Hades", 20)).thenReturn(new ProviderSearchResult(List.of(steam), null));
        when(juegoDao.search("Hades", 20, 0)).thenReturn(List.of(rawg, steam));
        when(juegoDao.countSearch("Hades")).thenReturn(2L);

        assertEquals(List.of(rawg, steam), service.buscar("Hades", 0, 20));
        verify(rawgService).buscar("Hades", 20);
        verify(steamService).buscar("Hades", 20);
        verify(juegoDao).search("Hades", 20, 0);
    }

    @Test
    void buscarCatalogoDevuelveAdvertenciasDeFuentesNoDisponibles() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RawgService rawgService = mock(RawgService.class);
        SteamService steamService = mock(SteamService.class);
        JuegoService service = new JuegoService(juegoDao, rawgService, steamService);
        when(rawgService.buscar("Hades", 20)).thenReturn(
                new ProviderSearchResult(List.of(), "RAWG no está disponible."));
        when(steamService.buscar("Hades", 20)).thenReturn(
                new ProviderSearchResult(List.of(), "No se pudo conectar con Steam."));
        when(juegoDao.search("Hades", 20, 0)).thenReturn(List.of());
        when(juegoDao.countSearch("Hades")).thenReturn(0L);

        var response = service.buscarCatalogo("Hades", 0, 20);

        assertEquals(List.of(), response.juegos());
        assertEquals(List.of("RAWG no está disponible.", "No se pudo conectar con Steam."),
                response.advertencias());
        assertEquals(0, response.page());
        assertEquals(0, response.totalElements());
    }

    @Test
    void lasPaginasSiguientesConsultanLaCacheSinVolverALlamarALosProveedores() {
        JuegoDao juegoDao = mock(JuegoDao.class);
        RawgService rawgService = mock(RawgService.class);
        SteamService steamService = mock(SteamService.class);
        JuegoService service = new JuegoService(juegoDao, rawgService, steamService);
        Juego juego = juego(21L, "Hades II");
        when(juegoDao.search("Hades", 20, 20)).thenReturn(List.of(juego));
        when(juegoDao.countSearch("Hades")).thenReturn(21L);

        var response = service.buscarCatalogo("Hades", 1, 20);

        assertEquals(List.of(juego), response.juegos());
        assertEquals(1, response.page());
        assertEquals(2, response.totalPages());
        assertFalse(response.hasNext());
        verifyNoInteractions(rawgService, steamService);
    }

    private Juego juego(Long id, String nombre) {
        Juego juego = new Juego();
        juego.setId(id);
        juego.setNombre(nombre);
        return juego;
    }
}
