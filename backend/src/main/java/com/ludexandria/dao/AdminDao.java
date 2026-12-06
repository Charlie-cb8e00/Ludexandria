package com.ludexandria.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class AdminDao {
    private final JdbcTemplate jdbc;

    public AdminDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listarUsuarios() {
        return jdbc.query(
                "SELECT id, email, nombre, rol, fecha_alta FROM usuario ORDER BY id",
                (rs, i) -> Map.of(
                        "id", rs.getLong("id"),
                        "email", rs.getString("email"),
                        "nombre", rs.getString("nombre"),
                        "rol", rs.getString("rol"),
                        "fechaAlta", rs.getTimestamp("fecha_alta").toInstant().toString()
                )
        );
    }

    public List<Map<String, Object>> listarConsumoIa() {
        return jdbc.query(
                """
                SELECT c.id_usuario, u.email, c.fecha, c.tokens
                FROM consumo_ia c
                JOIN usuario u ON u.id = c.id_usuario
                ORDER BY c.fecha DESC
                LIMIT 200
                """,
                (rs, i) -> Map.of(
                        "idUsuario", rs.getLong("id_usuario"),
                        "email", rs.getString("email"),
                        "fecha", rs.getDate("fecha").toString(),
                        "tokens", rs.getInt("tokens")
                )
        );
    }

    public Map<String, Object> estadisticas() {
        return Map.of(
                "usuarios", contar("usuario"),
                "juegos", contar("juego"),
                "entradasBiblioteca", contar("biblioteca")
        );
    }

    private int contar(String tabla) {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabla, Integer.class);
        return total == null ? 0 : total;
    }
}
