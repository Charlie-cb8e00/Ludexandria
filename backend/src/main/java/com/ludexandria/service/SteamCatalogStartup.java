package com.ludexandria.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SteamCatalogStartup implements ApplicationRunner {
    private final SteamCatalogSyncService steamCatalogSyncService;

    public SteamCatalogStartup(SteamCatalogSyncService steamCatalogSyncService) {
        this.steamCatalogSyncService = steamCatalogSyncService;
    }

    @Override
    public void run(ApplicationArguments args) {
        steamCatalogSyncService.iniciarEnSegundoPlano();
    }
}
