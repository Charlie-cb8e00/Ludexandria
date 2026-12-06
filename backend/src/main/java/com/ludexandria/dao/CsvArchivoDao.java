package com.ludexandria.dao;

import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.springframework.stereotype.Repository;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Repository
public class CsvArchivoDao implements ArchivoDao {
    @Override
    public List<FilaCsv> leerCsv(MultipartFile archivo) throws IOException {
        List<FilaCsv> filas = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(archivo.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            boolean primera = true;
            int numeroLinea = 0;
            while ((linea = reader.readLine()) != null) {
                numeroLinea++;
                linea = linea.trim();
                if (linea.isEmpty()) continue;

                if (primera) {
                    primera = false;
                    String cabecera = linea.toLowerCase();
                    if (cabecera.contains("nombre")
                            && (cabecera.contains("estado") || cabecera.contains("plataforma"))) {
                        continue;
                    }
                }

                String[] columnas = parsearLinea(linea);
                if (filas.size() >= MAX_FILAS_IMPORTACION) {
                    throw new LimiteFilasException();
                }
                filas.add(new FilaCsv(
                        numeroLinea,
                        columna(columnas, 0),
                        columna(columnas, 1),
                        columna(columnas, 2),
                        columna(columnas, 3),
                        columna(columnas, 4)
                ));
            }
        }
        return filas;
    }

    @Override
    public String exportarCsv(List<BibliotecaItem> biblioteca) {
        StringBuilder csv = new StringBuilder("nombre,plataforma,estado,nota,horas\r\n");
        for (BibliotecaItem item : biblioteca) {
            Juego juego = item.getJuego();
            csv.append(campo(juego.getNombre())).append(',')
                    .append(campo(plataforma(juego))).append(',')
                    .append(campo(item.getEstado())).append(',')
                    .append(item.getNotaPersonal() == null ? "" : item.getNotaPersonal()).append(',')
                    .append(item.getHorasJugadas() == null ? "" : item.getHorasJugadas())
                    .append("\r\n");
        }
        return csv.toString();
    }

    private String columna(String[] columnas, int indice) {
        return indice < columnas.length ? columnas[indice].trim() : "";
    }

    private String[] parsearLinea(String linea) {
        List<String> columnas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean entreComillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char caracter = linea.charAt(i);
            if (caracter == '"') {
                if (entreComillas && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else {
                    entreComillas = !entreComillas;
                }
            } else if (caracter == ',' && !entreComillas) {
                columnas.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(caracter);
            }
        }
        columnas.add(actual.toString());
        return columnas.toArray(String[]::new);
    }

    private String plataforma(Juego juego) {
        String resumen = juego.getResumen();
        String prefijo = "Plataforma: ";
        return resumen != null && resumen.startsWith(prefijo) ? resumen.substring(prefijo.length()) : "";
    }

    private String campo(String valor) {
        if (valor == null) return "";
        if (valor.contains(",") || valor.contains("\"") || valor.contains("\r") || valor.contains("\n")) {
            return "\"" + valor.replace("\"", "\"\"") + "\"";
        }
        return valor;
    }
}
