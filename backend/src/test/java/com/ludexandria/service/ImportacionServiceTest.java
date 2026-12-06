package com.ludexandria.service;

import com.ludexandria.dao.ArchivoDao;
import com.ludexandria.dao.ArchivoDao.FilaCsv;
import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ImportacionServiceTest {

    @Test
    void importarCsvConservaComasYComillasDoblesEnElNombre() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        ArchivoDao archivoDao = mock(ArchivoDao.class);
        when(juegoDao.findByNombreExacto("Hades, \"el inframundo\"")).thenReturn(Optional.empty());
        when(juegoDao.insert(any(Juego.class))).thenAnswer(invocation -> {
            Juego juego = invocation.getArgument(0);
            juego.setId(3L);
            return juego;
        });
        when(bibliotecaDao.findByUsuario(7L, null)).thenReturn(List.of());
        when(archivoDao.leerCsv(any())).thenReturn(List.of(
                new FilaCsv(2, "Hades, \"el inframundo\"", "", "jugando", "9.5", "12")));
        MockMultipartFile csv = new MockMultipartFile(
                "file",
                "biblioteca.csv",
                "text/csv",
                "contenido".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        Map<String, Object> response = new ImportacionService(juegoDao, bibliotecaDao, archivoDao)
                .importarCsv(7L, csv);

        assertEquals(1, response.get("importados"));
        assertEquals(0, response.get("fallidos"));
        verify(juegoDao).insert(argThat(juego ->
                "Hades, \"el inframundo\"".equals(juego.getNombre())));
        verify(archivoDao).leerCsv(csv);
    }
}
