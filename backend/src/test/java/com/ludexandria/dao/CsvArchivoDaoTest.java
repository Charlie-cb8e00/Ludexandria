package com.ludexandria.dao;

import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvArchivoDaoTest {
    private final CsvArchivoDao dao = new CsvArchivoDao();

    @Test
    void leeCabeceraYCamposConComasYComillasEscapadas() throws Exception {
        MockMultipartFile archivo = new MockMultipartFile(
                "file",
                "biblioteca.csv",
                "text/csv",
                ("nombre,plataforma,estado,nota,horas\r\n"
                        + "\"Hades, \"\"el inframundo\"\"\",PC,jugando,9.5,12\r\n")
                        .getBytes(StandardCharsets.UTF_8));

        List<ArchivoDao.FilaCsv> filas = dao.leerCsv(archivo);

        assertEquals(1, filas.size());
        assertEquals(new ArchivoDao.FilaCsv(2, "Hades, \"el inframundo\"", "PC", "jugando", "9.5", "12"),
                filas.get(0));
    }

    @Test
    void exportaBibliotecaCompletaEscapandoComasYComillas() {
        Juego juego = new Juego();
        juego.setNombre("Hades, \"el inframundo\"");
        juego.setResumen("Plataforma: PC");
        BibliotecaItem item = new BibliotecaItem();
        item.setJuego(juego);
        item.setEstado("jugando");
        item.setNotaPersonal(9.5);
        item.setHorasJugadas(12.0);

        assertEquals("nombre,plataforma,estado,nota,horas\r\n"
                + "\"Hades, \"\"el inframundo\"\"\",PC,jugando,9.5,12.0\r\n",
                dao.exportarCsv(List.of(item)));
    }

    @Test
    void rechazaMasFilasQueElLimiteConfigurado() {
        String contenido = String.join("\n",
                Collections.nCopies(ArchivoDao.MAX_FILAS_IMPORTACION + 1, "Juego"));
        MockMultipartFile archivo = new MockMultipartFile(
                "file", "biblioteca.csv", "text/csv", contenido.getBytes(StandardCharsets.UTF_8));

        org.junit.jupiter.api.Assertions.assertThrows(
                ArchivoDao.LimiteFilasException.class, () -> dao.leerCsv(archivo));
    }
}
