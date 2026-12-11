package com.ludexandria.controller;

import com.ludexandria.service.AdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/usuarios")
    public List<Map<String, Object>> listarUsuarios() {
        return adminService.listarUsuarios();
    }

    @PutMapping("/usuarios/{id}/rol")
    public Map<String, Object> cambiarRol(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return adminService.cambiarRol(id, body.getOrDefault("rol", ""));
    }

    @GetMapping("/consumo-ia")
    public List<Map<String, Object>> consumoIa() {
        return adminService.listarConsumoIa();
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return adminService.estadisticas();
    }
}
