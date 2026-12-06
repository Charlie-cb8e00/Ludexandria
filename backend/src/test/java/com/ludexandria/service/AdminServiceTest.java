package com.ludexandria.service;

import com.ludexandria.dao.AdminDao;
import com.ludexandria.dao.UsuarioDao;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AdminServiceTest {
    @Test
    void cambiaRolTrasValidarloYEncontrarElUsuario() {
        AdminDao adminDao = mock(AdminDao.class);
        UsuarioDao usuarioDao = mock(UsuarioDao.class);
        Usuario usuario = new Usuario();
        usuario.setEmail("user@example.com");
        when(usuarioDao.findById(7L)).thenReturn(Optional.of(usuario));
        AdminService service = new AdminService(adminDao, usuarioDao);

        Map<String, Object> resultado = service.cambiarRol(7L, "admin");

        assertEquals(Map.of("id", 7L, "email", "user@example.com", "rol", "ADMIN"), resultado);
        verify(usuarioDao).updateRol(7L, "ADMIN");
    }

    @Test
    void rechazaRolesInvalidosSinAccederALaBaseDeDatos() {
        AdminDao adminDao = mock(AdminDao.class);
        UsuarioDao usuarioDao = mock(UsuarioDao.class);
        AdminService service = new AdminService(adminDao, usuarioDao);

        ApiException error = assertThrows(ApiException.class, () -> service.cambiarRol(7L, "owner"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(usuarioDao);
    }

    @Test
    void devuelve404SiNoExisteElUsuario() {
        AdminDao adminDao = mock(AdminDao.class);
        UsuarioDao usuarioDao = mock(UsuarioDao.class);
        when(usuarioDao.findById(7L)).thenReturn(Optional.empty());
        AdminService service = new AdminService(adminDao, usuarioDao);

        ApiException error = assertThrows(ApiException.class, () -> service.cambiarRol(7L, "USER"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(usuarioDao, never()).updateRol(anyLong(), anyString());
    }
}
