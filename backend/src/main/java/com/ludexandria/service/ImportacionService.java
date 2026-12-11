package com.ludexandria.service;

import com.ludexandria.dao.BibliotecaDao;
import com.ludexandria.dao.ArchivoDao;
import com.ludexandria.dao.ArchivoDao.FilaCsv;
import com.ludexandria.dao.ArchivoDao.LimiteFilasException;
import com.ludexandria.dao.JuegoDao;
import com.ludexandria.exception.ApiException;
import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.model.Juego;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.*;

@Service
public class ImportacionService {

    private static final Set<String> ESTADOS = Set.of(
            "pendiente", "jugando", "completado", "abandonado"
    );

    private final JuegoDao juegoDao;
    private final BibliotecaDao bibliotecaDao;
    private final ArchivoDao archivoDao;

    public ImportacionService(JuegoDao juegoDao, BibliotecaDao bibliotecaDao, ArchivoDao archivoDao) {
        this.juegoDao = juegoDao;
        this.bibliotecaDao = bibliotecaDao;
        this.archivoDao = archivoDao;
    }

    public Map<String, Object> importarCsv(Long idUsuario, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Archivo vacío");
        }
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("").toLowerCase();
        if (!name.endsWith(".csv")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Solo se admiten archivos CSV");
        }
        String contentType = Optional.ofNullable(file.getContentType()).orElse("")
                .split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!Set.of("text/csv", "application/vnd.ms-excel").contains(contentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El tipo de contenido debe ser CSV");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El archivo supera 5 MB");
        }

        List<FilaCsv> filas;
        try {
            filas = archivoDao.leerCsv(file);
        } catch (LimiteFilasException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No se pudo leer el CSV");
        }

        int importados = 0;
        int existentes = 0;
        int fallidos = 0;
        List<String> errores = new ArrayList<>();
        List<String> advertencias = new ArrayList<>();
        Set<Long> idsEnBiblioteca = new HashSet<>(bibliotecaDao.findJuegoIdsByUsuario(idUsuario));

        for (FilaCsv fila : filas) {
            String nombre = fila.nombre();
            if (nombre == null || nombre.isBlank()) {
                fallidos++;
                errores.add("Línea " + fila.numeroLinea() + ": nombre vacío");
                continue;
            }

            String plataforma = fila.plataforma();
            String estado = fila.estado() == null || fila.estado().isBlank()
                    ? "pendiente" : fila.estado().toLowerCase(Locale.ROOT);
            Double nota = parsearNumero(fila.nota(), "nota", 0.0, 10.0, fila.numeroLinea(), advertencias);
            Double horas = parsearNumero(fila.horas(), "horas", 0.0, Double.MAX_VALUE,
                    fila.numeroLinea(), advertencias);
            if (horas == null) horas = 0.0;
            if (!ESTADOS.contains(estado)) estado = "pendiente";

            try {
                Juego encontrado = juegoDao.findByNombreExacto(nombre).orElse(null);

                final Juego juego;
                if (encontrado == null) {
                    Juego nuevo = new Juego();
                    nuevo.setNombre(nombre);
                    nuevo.setResumen(plataforma == null || plataforma.isBlank()
                            ? null : "Plataforma: " + plataforma);
                    nuevo.setUltimaActualizacion(Instant.now());
                    juego = juegoDao.insert(nuevo);
                } else {
                    juego = encontrado;
                }

                Long idJuego = juego.getId();
                if (idsEnBiblioteca.contains(idJuego)) {
                    existentes++;
                    continue;
                }

                BibliotecaItem item = new BibliotecaItem();
                item.setIdUsuario(idUsuario);
                item.setIdJuego(idJuego);
                item.setEstado(estado);
                item.setNotaPersonal(nota);
                item.setHorasJugadas(horas);
                bibliotecaDao.insert(item);
                idsEnBiblioteca.add(idJuego);
                importados++;
            } catch (Exception e) {
                fallidos++;
                errores.add("Línea " + fila.numeroLinea() + ": " + e.getMessage());
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("importados", importados);
        res.put("yaExistentes", existentes);
        res.put("fallidos", fallidos);
        res.put("errores", errores);
        res.put("advertencias", advertencias);
        return res;
    }

    private Double parsearNumero(String valor, String campo, double minimo, double maximo,
                                 int numeroLinea, List<String> advertencias) {
        if (valor == null || valor.isBlank()) return null;
        try {
            double numero = Double.parseDouble(valor.replace(",", "."));
            if (!Double.isFinite(numero) || numero < minimo || numero > maximo) {
                anadirAdvertencia(numeroLinea, campo, valor, advertencias);
                return null;
            }
            return numero;
        } catch (NumberFormatException e) {
            anadirAdvertencia(numeroLinea, campo, valor, advertencias);
            return null;
        }
    }

    private void anadirAdvertencia(int numeroLinea, String campo, String valor, List<String> advertencias) {
        String valorSeguro = valor.replaceAll("\\p{Cntrl}", "?");
        if (valorSeguro.length() > 40) valorSeguro = valorSeguro.substring(0, 40) + "…";
        advertencias.add("Línea " + numeroLinea + ": valor no válido para " + campo + " («" + valorSeguro + "»).");
    }
}
