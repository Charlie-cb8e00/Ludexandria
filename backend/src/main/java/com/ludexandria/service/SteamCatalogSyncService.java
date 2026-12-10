package com.ludexandria.service;

import com.ludexandria.dao.SteamCatalogDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class SteamCatalogSyncService {
    private static final Logger log = LoggerFactory.getLogger(SteamCatalogSyncService.class);

    private final SteamCatalogDao steamCatalogDao;
    private final SteamAppCatalogClient steamAppCatalogClient;

    public SteamCatalogSyncService(
            SteamCatalogDao steamCatalogDao,
            SteamAppCatalogClient steamAppCatalogClient) {
        this.steamCatalogDao = steamCatalogDao;
        this.steamAppCatalogClient = steamAppCatalogClient;
    }

    public CompletableFuture<Void> iniciarEnSegundoPlano() {
        return CompletableFuture.runAsync(this::sincronizar)
                .whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                                ? failure.getCause() : failure;
                        log.error("No se pudo importar el catálogo de Steam; se reintentará en otro arranque.",
                                cause);
                    }
                });
    }

    public void sincronizar() {
        if (!steamCatalogDao.debeSincronizar()) {
            log.info("El catálogo de Steam ya está actualizado; se omite la importación.");
            return;
        }

        log.info("Iniciando la importación del catálogo completo de aplicaciones de Steam.");
        AtomicInteger procesadas = new AtomicInteger();
        SteamAppCatalogClient.Importacion resultado = steamAppCatalogClient.importar(lote -> {
            steamCatalogDao.importarApps(lote);
            int total = procesadas.addAndGet(lote.size());
            if (total % 10_000 == 0) {
                log.info("Importación de Steam en curso: {} aplicaciones procesadas.", total);
            }
        });
        steamCatalogDao.registrarSincronizacionCompleta();
        log.info("Importación de Steam completada: {} aplicaciones agregadas o actualizadas; {} omitidas.",
                resultado.importadas(), resultado.omitidas());
    }
}
