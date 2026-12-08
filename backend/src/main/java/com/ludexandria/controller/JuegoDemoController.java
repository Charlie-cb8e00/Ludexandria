package com.ludexandria.controller;

import com.ludexandria.model.Juego;
import com.ludexandria.service.JuegoService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Profile("dev")
@RestController
@RequestMapping("/api/juegos")
public class JuegoDemoController {
    private final JuegoService juegoService;

    public JuegoDemoController(JuegoService juegoService) {
        this.juegoService = juegoService;
    }

    @PostMapping("/demo")
    public Juego crearDemo(@RequestBody Map<String, String> body) {
        return juegoService.crearDemo(body.getOrDefault("nombre", "Juego demo"));
    }
}
