package com.ludexandria.dao;

import com.ludexandria.model.BibliotecaItem;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface ArchivoDao {
    List<FilaCsv> leerCsv(MultipartFile archivo) throws IOException;

    String exportarCsv(List<BibliotecaItem> biblioteca);

    record FilaCsv(int numeroLinea, String nombre, String plataforma, String estado, String nota, String horas) {
    }
}
