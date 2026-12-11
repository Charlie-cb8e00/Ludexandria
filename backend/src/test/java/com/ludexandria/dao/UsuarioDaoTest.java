package com.ludexandria.dao;

import com.ludexandria.model.Usuario;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class UsuarioDaoTest {
    @Test
    void buscaUsuarioConPreparedStatementYCierraLosRecursos() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet resultSet = mock(ResultSet.class);
        Instant fechaAlta = Instant.parse("2026-01-02T03:04:05Z");
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT * FROM usuario WHERE email = ?")).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getLong("id")).thenReturn(7L);
        when(resultSet.getString("email")).thenReturn("user@example.com");
        when(resultSet.getString("password_hash")).thenReturn("hash");
        when(resultSet.getString("nombre")).thenReturn("Usuario");
        when(resultSet.getString("rol")).thenReturn("USER");
        when(resultSet.getTimestamp("fecha_alta")).thenReturn(Timestamp.from(fechaAlta));

        Optional<Usuario> resultado = new UsuarioDao(dataSource).findByEmail("user@example.com");

        assertTrue(resultado.isPresent());
        assertEquals(7L, resultado.get().getId());
        assertEquals(fechaAlta, resultado.get().getFechaAlta());
        verify(statement).setObject(1, "user@example.com");
        verify(resultSet).close();
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void insertaYAsignaElIdGenerado() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet generatedKeys = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString(), eq(Statement.RETURN_GENERATED_KEYS))).thenReturn(statement);
        when(statement.getGeneratedKeys()).thenReturn(generatedKeys);
        when(generatedKeys.next()).thenReturn(true);
        when(generatedKeys.getLong(1)).thenReturn(42L);
        Usuario usuario = new Usuario();
        usuario.setEmail("user@example.com");
        usuario.setPasswordHash("hash");
        usuario.setNombre("Usuario");
        usuario.setRol("USER");

        Usuario resultado = new UsuarioDao(dataSource).insert(usuario);

        assertEquals(42L, resultado.getId());
        verify(statement).setString(1, "user@example.com");
        verify(statement).setString(2, "hash");
        verify(statement).setString(3, "Usuario");
        verify(statement).setString(4, "USER");
        verify(generatedKeys).close();
        verify(statement).close();
        verify(connection).close();
    }
}
