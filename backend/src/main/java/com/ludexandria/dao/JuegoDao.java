package com.ludexandria.dao;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.ludexandria.model.Juego;

@Repository
public class JuegoDao {
    private final JdbcTemplate jdbc;

    private final RowMapper<Juego> mapper = (rs, i) -> {
        Juego j = new Juego();
        j.setId(rs.getLong("id"));
        long igdb = rs.getLong("igdb_id");
        if (!rs.wasNull()) j.setIgdbId(igdb);
        long steamAppId = rs.getLong("steam_app_id");
        if (!rs.wasNull()) j.setSteamAppId(steamAppId);
        j.setNombre(rs.getString("nombre"));
        j.setResumen(rs.getString("resumen"));
        Date d = rs.getDate("fecha_salida");
        if (d != null) j.setFechaSalida(d.toLocalDate());
        double nota = rs.getDouble("nota_igdb");
        if (!rs.wasNull()) j.setNotaIgdb(nota);
        int duracionMinutos = rs.getInt("duracion_minutos");
        if (!rs.wasNull()) j.setDuracionMinutos(duracionMinutos);
        j.setUrlPortada(rs.getString("url_portada"));
        Timestamp ts = rs.getTimestamp("ultima_actualizacion");
        if (ts != null) j.setUltimaActualizacion(ts.toInstant());
        return j;
    };

    public JuegoDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Juego> search(String texto, int limit, long offset) {
        String q = "%" + (texto == null ? "" : texto.trim()) + "%";
        List<Juego> juegos = jdbc.query(
            "SELECT * FROM juego WHERE LOWER(nombre) LIKE LOWER(?) ORDER BY nombre, id LIMIT ? OFFSET ?",
            mapper, q, limit, offset
        );
        cargarMetadatos(juegos);
        return juegos;
    }

    public long countSearch(String texto) {
        String q = "%" + (texto == null ? "" : texto.trim()) + "%";
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM juego WHERE LOWER(nombre) LIKE LOWER(?)", Long.class, q);
        return count == null ? 0 : count;
    }

    public List<Juego> findNotInLibrary(Long idUsuario, int limit) {
        List<Juego> juegos = jdbc.query(
                """
                SELECT j.* FROM juego j
                WHERE NOT EXISTS (
                    SELECT 1 FROM biblioteca b
                    WHERE b.id_usuario = ? AND b.id_juego = j.id
                )
                ORDER BY CASE WHEN j.nota_igdb IS NULL THEN 1 ELSE 0 END,
                         j.nota_igdb DESC, j.ultima_actualizacion DESC, j.id
                LIMIT ?
                """,
                mapper, idUsuario, limit
        );
        cargarMetadatos(juegos);
        return juegos;
    }

    public Optional<Juego> findById(Long id) {
        List<Juego> list = jdbc.query("SELECT * FROM juego WHERE id = ?", mapper, id);
        cargarMetadatos(list);
        return list.stream().findFirst();
    }

    public Optional<Juego> findByNombreExacto(String nombre) {
        var list = jdbc.query("SELECT * FROM juego WHERE LOWER(nombre) = LOWER(?) ORDER BY id LIMIT 1", mapper, nombre);
        return list.stream().findFirst();
    }

    public List<Juego> findByNombres(List<String> nombres) {
        if (nombres.isEmpty()) return List.of();
        String placeholders = String.join(",", Collections.nCopies(nombres.size(), "?"));
        String sql = "SELECT * FROM juego WHERE LOWER(nombre) IN (" + placeholders + ") ORDER BY id";
        Object[] nombresNormalizados = nombres.stream()
                .map(nombre -> nombre.toLowerCase(Locale.ROOT))
                .toArray();
        List<Juego> juegos = jdbc.query(sql, mapper, nombresNormalizados);
        cargarMetadatos(juegos);
        return juegos;
    }

    public List<Juego> findMissingMetadata(int limit) {
        int boundedLimit = Math.min(Math.max(limit, 0), 1000);
        if (boundedLimit == 0) return List.of();
        List<Juego> juegos = jdbc.query("""
                SELECT j.* FROM juego j
                WHERE NOT EXISTS (
                    SELECT 1 FROM juego_plataforma p WHERE p.id_juego = j.id
                ) OR NOT EXISTS (
                    SELECT 1 FROM juego_etiqueta e WHERE e.id_juego = j.id
                )
                ORDER BY CASE WHEN j.nota_igdb IS NULL THEN 1 ELSE 0 END,
                         j.nota_igdb DESC, j.id
                LIMIT ?
                """, mapper, boundedLimit);
        cargarMetadatos(juegos);
        return juegos;
    }

    public Optional<Juego> findByIgdbId(Long igdbId) {
        var list = jdbc.query("SELECT * FROM juego WHERE igdb_id = ?", mapper, igdbId);
        return list.stream().findFirst();
    }

    public Optional<Juego> findBySteamAppId(Long steamAppId) {
        var list = jdbc.query("SELECT * FROM juego WHERE steam_app_id = ?", mapper, steamAppId);
        return list.stream().findFirst();
    }

    @Transactional
    public List<Juego> insertAll(List<Juego> juegos) {
        if (juegos.isEmpty()) return List.of();
        // Inserta todos los títulos en una sola consulta para reducir viajes a MySQL.
        String values = String.join(",", Collections.nCopies(juegos.size(), "(?,?,?,?,?,?,?,?,?)"));
        String sql = "INSERT INTO juego (igdb_id, steam_app_id, nombre, resumen, fecha_salida, nota_igdb, "
                + "duracion_minutos, url_portada, ultima_actualizacion) VALUES " + values;
        List<Object> parameters = new ArrayList<>(juegos.size() * 9);
        for (Juego juego : juegos) {
            parameters.add(juego.getIgdbId());
            parameters.add(juego.getSteamAppId());
            parameters.add(juego.getNombre());
            parameters.add(juego.getResumen());
            parameters.add(juego.getFechaSalida());
            parameters.add(juego.getNotaIgdb());
            parameters.add(juego.getDuracionMinutos());
            parameters.add(juego.getUrlPortada());
            parameters.add(juego.getUltimaActualizacion() == null
                    ? null : Timestamp.from(juego.getUltimaActualizacion()));
        }
        jdbc.update(sql, parameters.toArray());
        List<Juego> insertados = findByNombres(juegos.stream().map(Juego::getNombre).toList());
        Map<String, Juego> porNombre = new LinkedHashMap<>();
        insertados.forEach(juego -> porNombre.putIfAbsent(normalizar(juego.getNombre()), juego));
        for (Juego juego : juegos) {
            Juego insertado = porNombre.get(normalizar(juego.getNombre()));
            if (insertado != null) guardarMetadatos(insertado.getId(), juego);
        }
        cargarMetadatos(insertados);
        return insertados;
    }

    public void updatePortadas(Map<Long, String> portadasPorJuego) {
        if (portadasPorJuego.isEmpty()) return;
        List<Object[]> parameters = portadasPorJuego.entrySet().stream()
                .map(entry -> new Object[]{entry.getValue(), entry.getKey()})
                .toList();
        jdbc.batchUpdate("UPDATE juego SET url_portada=? WHERE id=?", parameters);
    }

    @Transactional
    public Juego insert(Juego j) {
        jdbc.update(
            "INSERT INTO juego (igdb_id, steam_app_id, nombre, resumen, fecha_salida, nota_igdb, duracion_minutos, url_portada, ultima_actualizacion) VALUES (?,?,?,?,?,?,?,?,?)",
            j.getIgdbId(), j.getSteamAppId(), j.getNombre(), j.getResumen(),
            j.getFechaSalida(), j.getNotaIgdb(), j.getDuracionMinutos(),
            j.getUrlPortada(), j.getUltimaActualizacion() == null ? null : Timestamp.from(j.getUltimaActualizacion())
        );
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        j.setId(id);
        guardarMetadatos(id, j);
        return j;
    }

    @Transactional
    public Juego saveOrUpdate(Juego incoming) {
        Optional<Juego> cached = incoming.getSteamAppId() == null
                ? Optional.empty()
                : findBySteamAppId(incoming.getSteamAppId());
        if (cached.isEmpty() && incoming.getIgdbId() != null) {
            cached = findByIgdbId(incoming.getIgdbId());
        }
        if (cached.isEmpty()) {
            cached = findByNombreExacto(incoming.getNombre());
        }
        if (cached.isEmpty()) {
            return insert(incoming);
        }

        Juego juego = cached.get();
        if (juego.getIgdbId() == null && incoming.getIgdbId() != null) {
            juego.setIgdbId(incoming.getIgdbId());
        }
        if (juego.getSteamAppId() == null && incoming.getSteamAppId() != null) {
            juego.setSteamAppId(incoming.getSteamAppId());
        }
        if (incoming.getResumen() != null && !incoming.getResumen().isBlank()) {
            juego.setResumen(incoming.getResumen());
        }
        if (incoming.getFechaSalida() != null) {
            juego.setFechaSalida(incoming.getFechaSalida());
        }
        if (incoming.getNotaIgdb() != null) {
            juego.setNotaIgdb(incoming.getNotaIgdb());
        }
        if (incoming.getUrlPortada() != null && !incoming.getUrlPortada().isBlank()
                && (incoming.getIgdbId() != null || juego.getUrlPortada() == null
                || juego.getUrlPortada().isBlank())) {
            juego.setUrlPortada(incoming.getUrlPortada());
        }
        juego.setUltimaActualizacion(incoming.getUltimaActualizacion());
        update(juego);
        guardarMetadatos(juego.getId(), incoming);
        return juego;
    }

    public void cargarMetadatos(List<Juego> juegos) {
        if (juegos.isEmpty()) return;
        List<Long> ids = juegos.stream().map(Juego::getId).filter(java.util.Objects::nonNull).toList();
        if (ids.isEmpty()) return;
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        Map<Long, List<String>> plataformas = new LinkedHashMap<>();
        Map<Long, List<String>> etiquetas = new LinkedHashMap<>();
        jdbc.query("SELECT id_juego, nombre FROM juego_plataforma WHERE id_juego IN (" + placeholders + ")",
                rs -> {
                    plataformas.computeIfAbsent(rs.getLong("id_juego"), ignored -> new ArrayList<>())
                            .add(rs.getString("nombre"));
                }, ids.toArray());
        jdbc.query("SELECT id_juego, nombre FROM juego_etiqueta WHERE id_juego IN (" + placeholders + ")",
                rs -> {
                    etiquetas.computeIfAbsent(rs.getLong("id_juego"), ignored -> new ArrayList<>())
                            .add(rs.getString("nombre"));
                }, ids.toArray());
        for (Juego juego : juegos) {
            juego.setPlataformas(plataformas.getOrDefault(juego.getId(), List.of()));
            juego.setEtiquetas(etiquetas.getOrDefault(juego.getId(), List.of()));
        }
    }

    private void guardarMetadatos(Long idJuego, Juego incoming) {
        if (idJuego == null) return;
        if (!incoming.getPlataformas().isEmpty()) {
            jdbc.update("DELETE FROM juego_plataforma WHERE id_juego = ?", idJuego);
            List<Object[]> plataformas = incoming.getPlataformas().stream()
                    .distinct()
                    .map(nombre -> new Object[]{idJuego, nombre})
                    .toList();
            jdbc.batchUpdate("INSERT INTO juego_plataforma (id_juego, nombre) VALUES (?,?)", plataformas);
        }
        if (!incoming.getEtiquetas().isEmpty()) {
            jdbc.update("DELETE FROM juego_etiqueta WHERE id_juego = ?", idJuego);
            List<Object[]> etiquetas = incoming.getEtiquetas().stream()
                    .distinct()
                    .map(nombre -> new Object[]{idJuego, nombre})
                    .toList();
            jdbc.batchUpdate("INSERT INTO juego_etiqueta (id_juego, nombre) VALUES (?,?)", etiquetas);
        }
    }

    private String normalizar(String nombre) {
        return nombre == null ? "" : nombre.toLowerCase(Locale.ROOT);
    }

    public void update(Juego j) {
        jdbc.update(
            """
            UPDATE juego SET igdb_id=?, steam_app_id=?, nombre=?, resumen=?, fecha_salida=?, nota_igdb=?,
              duracion_minutos=?, url_portada=?, ultima_actualizacion=?
            WHERE id=?
            """,
            j.getIgdbId(), j.getSteamAppId(), j.getNombre(), j.getResumen(), j.getFechaSalida(), j.getNotaIgdb(),
            j.getDuracionMinutos(), j.getUrlPortada(),
            j.getUltimaActualizacion() == null ? null : Timestamp.from(j.getUltimaActualizacion()),
            j.getId()
        );
    }

    @Transactional
    public void actualizarMetadatos(Long idJuego, List<String> plataformas, List<String> etiquetas) {
        Juego metadatos = new Juego();
        metadatos.setPlataformas(plataformas);
        metadatos.setEtiquetas(etiquetas);
        guardarMetadatos(idJuego, metadatos);
    }
}
