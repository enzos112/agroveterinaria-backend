package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.CrearUnidadDTO;
import com.agroveterinaria.gestion.dto.response.UnidadMedidaResponseDTO;
import com.agroveterinaria.gestion.service.UnidadMedidaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/unidades")
@RequiredArgsConstructor
public class UnidadMedidaController {

    private final UnidadMedidaService unidadService;

    @GetMapping
    public ResponseEntity<Page<UnidadMedidaResponseDTO>> listarPaginado(
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(unidadService.listarPaginado(pageable));
    }

    @GetMapping("/todas")
    public ResponseEntity<List<UnidadMedidaResponseDTO>> listarTodas() {
        return ResponseEntity.ok(unidadService.listarTodos());
    }

    @PostMapping
    public ResponseEntity<UnidadMedidaResponseDTO> crear(@Valid @RequestBody CrearUnidadDTO dto) {
        return ResponseEntity.ok(unidadService.crear(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UnidadMedidaResponseDTO> actualizar(@PathVariable Long id, @Valid @RequestBody CrearUnidadDTO dto) {
        return ResponseEntity.ok(unidadService.actualizar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        unidadService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}