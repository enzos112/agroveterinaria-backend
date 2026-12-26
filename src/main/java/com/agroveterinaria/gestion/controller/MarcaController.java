package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.CrearMarcaDTO;
import com.agroveterinaria.gestion.dto.response.MarcaResponseDTO;
import com.agroveterinaria.gestion.service.MarcaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/marcas")
@RequiredArgsConstructor
public class MarcaController {

    private final MarcaService marcaService;

    @GetMapping
    public ResponseEntity<Page<MarcaResponseDTO>> listarPaginado(
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(marcaService.listarPaginado(pageable));
    }

    @GetMapping("/todas")
    public ResponseEntity<List<MarcaResponseDTO>> listarTodas() {
        return ResponseEntity.ok(marcaService.listarTodos());
    }

    @PostMapping
    public ResponseEntity<MarcaResponseDTO> crear(@Valid @RequestBody CrearMarcaDTO dto) {
        return ResponseEntity.ok(marcaService.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MarcaResponseDTO> actualizar(@PathVariable Long id, @Valid @RequestBody CrearMarcaDTO dto) {
        return ResponseEntity.ok(marcaService.actualizar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        marcaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}