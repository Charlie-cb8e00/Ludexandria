package com.ludexandria.controller;

import com.ludexandria.dto.RecomendacionRequest;
import com.ludexandria.dto.RecomendacionResponse;
import com.ludexandria.service.RecomendacionService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recomendaciones")
public class RecomendacionController {
    private final RecomendacionService recomendacionService;

    public RecomendacionController(RecomendacionService recomendacionService) {
        this.recomendacionService = recomendacionService;
    }

    @PostMapping
    public RecomendacionResponse recomendar(Authentication auth, @Valid @RequestBody RecomendacionRequest req) {
        Long uid = Long.valueOf(auth.getName());
        return recomendacionService.recomendar(uid, req);
    }
}
