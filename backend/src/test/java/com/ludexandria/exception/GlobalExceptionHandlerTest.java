package com.ludexandria.exception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void registraExcepcionesNoControladasSinDevolverDetallesInternos(CapturedOutput output) {
        var response = handler.handleGeneric(new IllegalStateException("detalle-interno-de-prueba"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("Error interno del servidor", response.getBody().get("message"));
        assertTrue(output.getAll().contains("detalle-interno-de-prueba"));
        assertFalse(response.getBody().get("message").contains("detalle-interno-de-prueba"));
    }

    @Test
    void registraErroresDeAplicacionYConservaSuStatus() {
        ApiException error = new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Límite diario alcanzado");

        var response = handler.handleApi(error);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        assertEquals("Límite diario alcanzado", response.getBody().get("message"));
    }
}
