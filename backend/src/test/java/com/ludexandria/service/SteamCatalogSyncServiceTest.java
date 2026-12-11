package com.ludexandria.service;

import com.ludexandria.dao.SteamCatalogDao;
import com.ludexandria.model.SteamApp;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SteamCatalogSyncServiceTest {

    @Test
    void guardaLotesYMarcaLaSincronizacionAlFinalizar() {
        SteamCatalogDao dao = mock(SteamCatalogDao.class);
        SteamAppCatalogClient client = mock(SteamAppCatalogClient.class);
        when(dao.debeSincronizar()).thenReturn(true);
        when(client.importar(any())).thenAnswer(invocation -> {
            Consumer<List<SteamApp>> consumer = invocation.getArgument(0);
            consumer.accept(List.of(new SteamApp(10, "Juego uno")));
            return new SteamAppCatalogClient.Importacion(1, 0);
        });

        new SteamCatalogSyncService(dao, client).sincronizar();

        verify(dao).importarApps(List.of(new SteamApp(10, "Juego uno")));
        verify(dao).registrarSincronizacionCompleta();
    }

    @Test
    void noMarcaComoCompletaUnaImportacionFallida() {
        SteamCatalogDao dao = mock(SteamCatalogDao.class);
        SteamAppCatalogClient client = mock(SteamAppCatalogClient.class);
        when(dao.debeSincronizar()).thenReturn(true);
        when(client.importar(any())).thenThrow(new RestClientException("Steam no disponible"));

        assertThrows(RestClientException.class, () -> new SteamCatalogSyncService(dao, client).sincronizar());

        verify(dao, never()).registrarSincronizacionCompleta();
    }

    @Test
    void omiteLaImportacionReciente() {
        SteamCatalogDao dao = mock(SteamCatalogDao.class);
        SteamAppCatalogClient client = mock(SteamAppCatalogClient.class);
        when(dao.debeSincronizar()).thenReturn(false);

        new SteamCatalogSyncService(dao, client).sincronizar();

        verifyNoInteractions(client);
        verify(dao, never()).registrarSincronizacionCompleta();
    }
}
