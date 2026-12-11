package com.ludexandria.service;

import com.ludexandria.dao.ArchivoDao;
import com.ludexandria.dao.ArchivoDao.FilaCsv;
import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
        when(bibliotecaDao.findJuegoIdsByUsuario(7L)).thenReturn(Set.of());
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
        verify(bibliotecaDao).findJuegoIdsByUsuario(7L);
        verify(bibliotecaDao, never()).findByUsuario(7L, null);
    }

    @Test
    void rechazaTipoDeContenidoQueNoEsCsvAntesDeLeerlo() {
        ArchivoDao archivoDao = mock(ArchivoDao.class);
        ImportacionService service = new ImportacionService(
                mock(JuegoDao.class), mock(BibliotecaDao.class), archivoDao);
        MockMultipartFile archivo = new MockMultipartFile(
                "file", "biblioteca.csv", "application/octet-stream", "Hades".getBytes(StandardCharsets.UTF_8));

        ApiException error = assertThrows(ApiException.class, () -> service.importarCsv(7L, archivo));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(archivoDao);
    }

    @Test
    void incluyeAvisosDeNumerosInvalidosYEvitaConsultarLaBibliotecaPorFila() throws Exception {
        JuegoDao juegoDao = mock(JuegoDao.class);
        BibliotecaDao bibliotecaDao = mock(BibliotecaDao.class);
        ArchivoDao archivoDao = mock(ArchivoDao.class);
        when(juegoDao.findByNombreExacto("Hades")).thenReturn(Optional.empty());
        when(juegoDao.insert(any(Juego.class))).thenAnswer(invocation -> {
            Juego juego = invocation.getArgument(0);
            juego.setId(3L);
            return juego;
        });
        when(bibliotecaDao.findJuegoIdsByUsuario(7L)).thenReturn(Set.of());
        when(archivoDao.leerCsv(any())).thenReturn(List.of(
                new FilaCsv(2, "Hades", "PC", "pendiente", "11", "NaN")));
        MockMultipartFile csv = new MockMultipartFile(
                "file", "biblioteca.csv", "text/csv", "contenido".getBytes(StandardCharsets.UTF_8));

        Map<String, Object> response = new ImportacionService(juegoDao, bibliotecaDao, archivoDao)
                .importarCsv(7L, csv);

        assertEquals(1, response.get("importados"));
        assertEquals(0, response.get("fallidos"));
        List<?> advertencias = (List<?>) response.get("advertencias");
        assertEquals(2, advertencias.size());
        assertTrue(advertencias.get(0).toString().contains("11"));
        assertTrue(advertencias.get(1).toString().contains("NaN"));
        verify(bibliotecaDao).findJuegoIdsByUsuario(7L);
        verify(bibliotecaDao, never()).findByUsuario(7L, null);
    }
}
