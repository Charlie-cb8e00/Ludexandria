package com.ludexandria.dao;

import com.ludexandria.model.BibliotecaItem;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface ArchivoDao {
    int MAX_FILAS_IMPORTACION = 10_000;

    List<FilaCsv> leerCsv(MultipartFile archivo) throws IOException;

    String exportarCsv(List<BibliotecaItem> biblioteca);

    record FilaCsv(int numeroLinea, String nombre, String plataforma, String estado, String nota, String horas) {
    }

    class LimiteFilasException extends IOException {
        private static final long serialVersionUID = 1L;

        public LimiteFilasException() {
            super("El CSV supera el límite de " + MAX_FILAS_IMPORTACION + " filas de datos.");
        }
    }
}
