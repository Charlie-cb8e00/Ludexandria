package com.ludexandria.service;

import com.ludexandria.dao.JuegoDao;
import com.ludexandria.model.Juego;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeminiStartupPrefetchService {
    private static final Logger log = LoggerFactory.getLogger(GeminiStartupPrefetchService.class);
    private static final int MAX_BATCHES = 2;
    private static final int BATCH_SIZE = 40;

    private final JuegoDao juegoDao;
    private final GeminiService geminiService;

    public GeminiStartupPrefetchService(JuegoDao juegoDao, GeminiService geminiService) {
        this.juegoDao = juegoDao;
        this.geminiService = geminiService;
    }

    public void precargarMetadatos() {
        if (!geminiService.isConfigured()) return;

        List<Juego> incompletos = juegoDao.findMissingMetadata(MAX_BATCHES * BATCH_SIZE);
        int loteActual = 0;
        for (int inicio = 0; inicio < incompletos.size(); inicio += BATCH_SIZE) {
            loteActual++;
            List<Juego> lote = incompletos.subList(
                    inicio, Math.min(inicio + BATCH_SIZE, incompletos.size()));
            GeminiService.Enriquecimiento enriquecimiento = geminiService.completarMetadatos(
                    lote.stream()
                            .map(juego -> new GeminiService.JuegoParaEnriquecer(
                                    juego.getId(), juego.getNombre()))
                            .toList());
            aplicarMetadatos(lote, enriquecimiento.juegos());
            log.info("Precarga de metadatos: lote {}/{} procesado por {} ({} tokens).",
                    loteActual, MAX_BATCHES, enriquecimiento.proveedor(), enriquecimiento.tokens());
        }
    }

    private void aplicarMetadatos(List<Juego> juegos, List<GeminiService.MetadatosJuego> enriquecidos) {
        Map<Long, GeminiService.MetadatosJuego> porId = new LinkedHashMap<>();
        enriquecidos.forEach(metadatos -> porId.put(metadatos.juegoId(), metadatos));
        for (Juego juego : juegos) {
            GeminiService.MetadatosJuego nuevos = porId.get(juego.getId());
            if (nuevos == null) continue;

            List<String> plataformas = juego.getPlataformas().isEmpty()
                    ? nuevos.plataformas() : List.of();
            List<String> generos = juego.getEtiquetas().isEmpty()
                    ? nuevos.generos() : List.of();
            if (!plataformas.isEmpty() || !generos.isEmpty()) {
                juegoDao.actualizarMetadatos(juego.getId(), plataformas, generos);
            }
        }
    }
}
