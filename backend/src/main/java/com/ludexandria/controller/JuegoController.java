package com.ludexandria.controller;

import com.ludexandria.dto.JuegoSearchResponse;
import com.ludexandria.model.Juego;
import com.ludexandria.service.JuegoService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/juegos")
public class JuegoController {
    private final JuegoService juegoService;

    public JuegoController(JuegoService juegoService) {
        this.juegoService = juegoService;
    }

    @GetMapping
    public List<Juego> buscar(
            Authentication auth,
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return juegoService.buscar(uid(auth), q, page, size);
    }

    @GetMapping("/buscar")
    public JuegoSearchResponse buscarCatalogo(
            Authentication auth,
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {
        return juegoService.buscarCatalogo(uid(auth), q, page, size);
    }

    @GetMapping("/fuentes")
    public Map<String, Boolean> fuentes() {
        return juegoService.fuentes();
    }

    @GetMapping("/{id}")
    public Juego detalle(@PathVariable Long id) {
        return juegoService.porId(id);
    }

    private Long uid(Authentication auth) {
        return Long.valueOf(auth.getName());
    }

}
