package com.ludexandria.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestValidationTest {
    private static Validator validator;
    private static AutoCloseable validatorFactory;

    @BeforeAll
    static void crearValidador() {
        var factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
        validatorFactory = factory::close;
    }

    @AfterAll
    static void cerrarValidador() throws Exception {
        validatorFactory.close();
    }

    @Test
    void recomendacionAceptaLimitesYRechazaTiempoFueraDeRango() {
        RecomendacionRequest request = new RecomendacionRequest();
        request.setTiempo(5);
        assertTrue(validator.validate(request).isEmpty());

        request.setTiempo(600);
        assertTrue(validator.validate(request).isEmpty());

        request.setTiempo(4);
        assertTrue(validator.validate(request).stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("tiempo")));
        request.setTiempo(601);
        assertTrue(validator.validate(request).stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("tiempo")));
    }

    @Test
    void recomendacionLimitaLongitudDePlataformaYAnimo() {
        RecomendacionRequest request = new RecomendacionRequest();
        request.setPlataforma("p".repeat(81));
        request.setAnimo("a".repeat(121));

        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("plataforma")));
        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("animo")));
    }

    @Test
    void bibliotecaRequestValidaIdEstadoNotaYHoras() {
        BibliotecaRequest request = new BibliotecaRequest();
        request.setIdJuego(1L);
        request.setNotaPersonal(10.0);
        request.setHorasJugadas(0.0);
        assertTrue(validator.validate(request).isEmpty());

        request.setIdJuego(null);
        request.setEstado("invalid");
        request.setNotaPersonal(10.1);
        request.setHorasJugadas(-1.0);
        var violations = validator.validate(request);

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("idJuego")));
        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("estado")));
        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("notaPersonal")));
        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("horasJugadas")));
    }
}
