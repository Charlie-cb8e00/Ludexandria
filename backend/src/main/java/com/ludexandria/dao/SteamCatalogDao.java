package com.ludexandria.dao;

import com.ludexandria.model.SteamApp;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Repository
@DependsOnDatabaseInitialization
public class SteamCatalogDao {
    private static final int SYNC_STATE_ID = 1;
    private static final Duration REFRESH_INTERVAL = Duration.ofDays(30);

    private final JdbcTemplate jdbc;

    public SteamCatalogDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void prepararEsquema() {
        Integer columnCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'juego' AND column_name = 'steam_app_id'
                """, Integer.class);
        if (columnCount == null) {
            throw new IllegalStateException("No se pudo comprobar la columna steam_app_id.");
        }
        if (columnCount == 0) {
            jdbc.execute("ALTER TABLE juego ADD COLUMN steam_app_id BIGINT NULL");
        }

        Integer indexCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'juego'
                  AND column_name = 'steam_app_id' AND non_unique = 0
                """, Integer.class);
        if (indexCount == null) {
            throw new IllegalStateException("No se pudo comprobar el índice único de Steam.");
        }
        if (indexCount == 0) {
            jdbc.execute("CREATE UNIQUE INDEX uq_juego_steam_app_id ON juego (steam_app_id)");
        }

        Integer nameIndexCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'juego'
                  AND column_name = 'nombre' AND seq_in_index = 1
                """, Integer.class);
        if (nameIndexCount == null) {
            throw new IllegalStateException("No se pudo comprobar el índice del nombre del juego.");
        }
        if (nameIndexCount == 0) {
            jdbc.execute("CREATE INDEX idx_juego_nombre ON juego (nombre)");
        }
        jdbc.update("INSERT IGNORE INTO steam_catalog_sync (id, completed_at) VALUES (?, NULL)",
                SYNC_STATE_ID);
    }

    public boolean debeSincronizar() {
        List<Timestamp> completedAt = jdbc.query(
                "SELECT completed_at FROM steam_catalog_sync WHERE id = ?",
                (rs, rowNum) -> rs.getTimestamp("completed_at"),
                SYNC_STATE_ID);
        if (completedAt.isEmpty() || completedAt.get(0) == null) return true;
        return completedAt.get(0).toInstant().isBefore(Instant.now().minus(REFRESH_INTERVAL));
    }

    public void registrarSincronizacionCompleta() {
        jdbc.update("UPDATE steam_catalog_sync SET completed_at = CURRENT_TIMESTAMP WHERE id = ?",
                SYNC_STATE_ID);
    }

    @Transactional
    public void importarApps(List<SteamApp> apps) {
        if (apps.isEmpty()) return;

        List<String> nombres = new ArrayList<>();
        List<Long> idsSteam = new ArrayList<>();
        for (SteamApp app : apps) {
            nombres.add(app.name());
            idsSteam.add(app.appId());
        }
        nombres = nombres.stream().distinct().toList();
        idsSteam = idsSteam.stream().distinct().toList();
        String placeholders = String.join(",", java.util.Collections.nCopies(nombres.size(), "?"));
        List<JuegoExistente> existentes = jdbc.query(
                "SELECT id, nombre FROM juego WHERE steam_app_id IS NULL AND nombre IN ("
                        + placeholders + ") ORDER BY id",
                (rs, rowNum) -> new JuegoExistente(rs.getLong("id"), rs.getString("nombre")),
                nombres.toArray());
        Map<String, JuegoExistente> porNombre = new HashMap<>();
        for (JuegoExistente existente : existentes) {
            porNombre.putIfAbsent(normalizar(existente.nombre()), existente);
        }

        String idsPlaceholders = String.join(",", java.util.Collections.nCopies(idsSteam.size(), "?"));
        Set<Long> idsYaAsignados = new HashSet<>(jdbc.queryForList(
                "SELECT steam_app_id FROM juego WHERE steam_app_id IN (" + idsPlaceholders + ")",
                Long.class, idsSteam.toArray()));

        List<SteamApp> pendientes = new ArrayList<>();
        for (SteamApp app : apps) {
            JuegoExistente existente = porNombre.remove(normalizar(app.name()));
            if (existente != null && idsYaAsignados.add(app.appId())) {
                int updated = jdbc.update(
                        "UPDATE juego SET steam_app_id = ? WHERE id = ? AND steam_app_id IS NULL",
                        app.appId(), existente.id());
                if (updated == 1) continue;
            }
            pendientes.add(app);
        }

        if (!pendientes.isEmpty()) {
            jdbc.batchUpdate("""
                    INSERT INTO juego (steam_app_id, nombre) VALUES (?, ?)
                    ON DUPLICATE KEY UPDATE nombre = IF(igdb_id IS NULL, VALUES(nombre), nombre)
                    """, pendientes, 500, (statement, app) -> {
                statement.setLong(1, app.appId());
                statement.setString(2, app.name());
            });
        }
    }

    private String normalizar(String nombre) {
        return nombre.toLowerCase(Locale.ROOT);
    }

    private record JuegoExistente(long id, String nombre) {
    }
}
