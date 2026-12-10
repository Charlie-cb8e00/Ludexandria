package com.ludexandria.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletionException;

@Component
public class SteamCatalogStartup implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SteamCatalogStartup.class);

    private final SteamCatalogSyncService steamCatalogSyncService;
    private final GeminiStartupPrefetchService geminiStartupPrefetchService;

    public SteamCatalogStartup(
            SteamCatalogSyncService steamCatalogSyncService,
            GeminiStartupPrefetchService geminiStartupPrefetchService) {
        this.steamCatalogSyncService = steamCatalogSyncService;
        this.geminiStartupPrefetchService = geminiStartupPrefetchService;
    }

    @Override
    public void run(ApplicationArguments args) {
        steamCatalogSyncService.iniciarEnSegundoPlano()
                .handle((ignored, failure) -> null)
                .thenRunAsync(geminiStartupPrefetchService::precargarMetadatos)
                .whenComplete((ignored, failure) -> {
                    if (failure != null) {
                        Throwable cause = failure instanceof CompletionException && failure.getCause() != null
                                ? failure.getCause() : failure;
                        log.warn("No se pudieron precargar los metadatos iniciales con IA ({})",
                                cause.getClass().getSimpleName());
                    }
                });
    }
}
