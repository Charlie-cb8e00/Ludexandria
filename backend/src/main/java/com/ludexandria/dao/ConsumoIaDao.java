package com.ludexandria.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ConsumoIaDao {
    private final JdbcTemplate jdbc;

    public ConsumoIaDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int bloquearYConsultarTokensHoy(Long idUsuario) {
        jdbc.update("""
                INSERT IGNORE INTO consumo_ia (id_usuario, fecha, tokens)
                VALUES (?, CURRENT_DATE, 0)
                """, idUsuario);
        Integer tokens = jdbc.queryForObject("""
                SELECT tokens FROM consumo_ia
                WHERE id_usuario = ? AND fecha = CURRENT_DATE
                FOR UPDATE
                """, Integer.class, idUsuario);
        return tokens == null ? 0 : tokens;
    }

    public void registrarRecomendacion(Long idUsuario, String peticion, String respuesta, int tokens) {
        jdbc.update("""
                INSERT INTO recomendacion_ia (id_usuario, peticion, respuesta, tokens)
                VALUES (?, ?, ?, ?)
                """, idUsuario, peticion, respuesta, tokens);
        jdbc.update("""
                UPDATE consumo_ia
                SET tokens = tokens + ?
                WHERE id_usuario = ? AND fecha = CURRENT_DATE
                """, tokens, idUsuario);
    }

    public void registrarUso(Long idUsuario, int tokens) {
        jdbc.update("""
                UPDATE consumo_ia
                SET tokens = tokens + ?
                WHERE id_usuario = ? AND fecha = CURRENT_DATE
                """, tokens, idUsuario);
    }
}
