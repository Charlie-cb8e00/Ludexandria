package com.ludexandria.dao;

import com.ludexandria.model.Usuario;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.support.SQLErrorCodeSQLExceptionTranslator;
import org.springframework.jdbc.support.SQLExceptionTranslator;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

@Repository
public class UsuarioDao {
    private final DataSource dataSource;
    private final SQLExceptionTranslator exceptionTranslator;

    public UsuarioDao(DataSource dataSource) {
        this.dataSource = dataSource;
        this.exceptionTranslator = new SQLErrorCodeSQLExceptionTranslator("MySQL");
    }

    public Optional<Usuario> findByEmail(String email) {
        return findOne("SELECT * FROM usuario WHERE email = ?", email, "buscar usuario por email");
    }

    public Optional<Usuario> findById(Long id) {
        return findOne("SELECT * FROM usuario WHERE id = ?", id, "buscar usuario por id");
    }

    private Optional<Usuario> findOne(String sql, Object parameter, String operation) {
        // A diferencia de JdbcTemplate, JDBC puro exige gestionar recursos y traducir SQLException explícitamente.
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, parameter);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw translate(operation, e);
        }
    }

    public Usuario insert(Usuario usuario) {
        String sql = "INSERT INTO usuario (email, password_hash, nombre, rol) VALUES (?,?,?,?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, usuario.getEmail());
            statement.setString(2, usuario.getPasswordHash());
            statement.setString(3, usuario.getNombre());
            statement.setString(4, usuario.getRol());
            statement.executeUpdate();
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new IllegalStateException("La base de datos no devolvió el id del usuario insertado.");
                }
                usuario.setId(generatedKeys.getLong(1));
            }
            return usuario;
        } catch (SQLException e) {
            throw translate("insertar usuario", e);
        }
    }

    public void updateRol(Long id, String rol) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE usuario SET rol = ? WHERE id = ?")) {
            statement.setString(1, rol);
            statement.setLong(2, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw translate("actualizar rol de usuario", e);
        }
    }

    private Usuario map(ResultSet resultSet) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(resultSet.getLong("id"));
        usuario.setEmail(resultSet.getString("email"));
        usuario.setPasswordHash(resultSet.getString("password_hash"));
        usuario.setNombre(resultSet.getString("nombre"));
        usuario.setRol(resultSet.getString("rol"));
        Timestamp fechaAlta = resultSet.getTimestamp("fecha_alta");
        if (fechaAlta != null) usuario.setFechaAlta(fechaAlta.toInstant());
        return usuario;
    }

    private DataAccessException translate(String operation, SQLException exception) {
        DataAccessException translated = exceptionTranslator.translate(operation, null, exception);
        return translated == null
                ? new DataAccessResourceFailureException(operation, exception)
                : translated;
    }
}
