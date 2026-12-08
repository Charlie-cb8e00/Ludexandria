package com.ludexandria.dto;

import java.util.List;
import java.util.Map;

public record RecomendacionResponse(
        List<Map<String, Object>> recomendaciones,
        String advertencia,
        String fuente) {
}
