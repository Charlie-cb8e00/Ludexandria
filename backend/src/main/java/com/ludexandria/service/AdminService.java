package com.ludexandria.service;

import com.ludexandria.dao.AdminDao;
import com.ludexandria.dao.UsuarioDao;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminService {
    private final AdminDao adminDao;
    private final UsuarioDao usuarioDao;

    public AdminService(AdminDao adminDao, UsuarioDao usuarioDao) {
        this.adminDao = adminDao;
        this.usuarioDao = usuarioDao;
    }

    public List<Map<String, Object>> listarUsuarios() {
        return adminDao.listarUsuarios();
    }

    public Map<String, Object> cambiarRol(Long id, String rol) {
        String rolNormalizado = rol == null ? "" : rol.toUpperCase(Locale.ROOT);
        if (!rolNormalizado.equals("USER") && !rolNormalizado.equals("ADMIN")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rol debe ser USER o ADMIN");
        }
        Usuario usuario = usuarioDao.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        usuarioDao.updateRol(id, rolNormalizado);
        return Map.of("id", id, "email", usuario.getEmail(), "rol", rolNormalizado);
    }

    public List<Map<String, Object>> listarConsumoIa() {
        return adminDao.listarConsumoIa();
    }

    public Map<String, Object> estadisticas() {
        return adminDao.estadisticas();
    }
}
