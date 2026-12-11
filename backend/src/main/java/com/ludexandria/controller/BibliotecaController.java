package com.ludexandria.controller;

import com.ludexandria.dao.ArchivoDao;
import com.ludexandria.dto.BibliotecaRequest;
import com.ludexandria.dto.PageResponse;
import com.ludexandria.model.BibliotecaItem;
import com.ludexandria.service.BibliotecaService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/biblioteca")
public class BibliotecaController {
    private final BibliotecaService bibliotecaService;
    private final ArchivoDao archivoDao;

    public BibliotecaController(BibliotecaService bibliotecaService, ArchivoDao archivoDao) {
        this.bibliotecaService = bibliotecaService;
        this.archivoDao = archivoDao;
    }

    private Long uid(Authentication auth) {
        return Long.valueOf(auth.getName());
    }

    @GetMapping
    public List<BibliotecaItem> listar(
            Authentication auth,
            @RequestParam(required = false) String estado) {
        return bibliotecaService.listar(uid(auth), estado);
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportar(Authentication auth) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("ludexandria-biblioteca.csv", StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok()
                .headers(headers)
                .body(archivoDao.exportarCsv(bibliotecaService.listar(uid(auth), null))
                        .getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/pagina")
    public PageResponse<BibliotecaItem> pagina(
            Authentication auth,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return bibliotecaService.pagina(uid(auth), estado, page, size);
    }

    @GetMapping("/juego/{idJuego}")
    public ResponseEntity<BibliotecaItem> porJuego(Authentication auth, @PathVariable Long idJuego) {
        return bibliotecaService.buscarPorJuego(uid(auth), idJuego)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.<BibliotecaItem>noContent().build());
    }

    @PostMapping("/populares")
    public Map<String, Integer> anadirPopulares(Authentication auth) {
        return bibliotecaService.anadirPopulares(uid(auth));
    }

    @PostMapping
    public BibliotecaItem anadir(Authentication auth, @Valid @RequestBody BibliotecaRequest req) {
        return bibliotecaService.anadir(uid(auth), req);
    }

    @PutMapping("/{id}")
    public BibliotecaItem actualizar(Authentication auth, @PathVariable Long id,
                                     @Valid @RequestBody BibliotecaRequest req) {
        return bibliotecaService.actualizar(uid(auth), id, req);
    }

    @DeleteMapping("/{id}")
    public void eliminar(Authentication auth, @PathVariable Long id) {
        bibliotecaService.eliminar(uid(auth), id);
    }
}
