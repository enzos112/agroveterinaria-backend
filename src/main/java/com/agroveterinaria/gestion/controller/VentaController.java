package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.AnularVentaDTO;
import com.agroveterinaria.gestion.dto.request.DevolverProductoDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import java.time.LocalDate;
import com.agroveterinaria.gestion.dto.request.RegistrarVentaDTO;
import com.agroveterinaria.gestion.dto.response.VentaResponseDTO;
import com.agroveterinaria.gestion.service.VentaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {

    private final VentaService ventaService;

    @PostMapping
    public ResponseEntity<VentaResponseDTO> registrarVenta(@Valid @RequestBody RegistrarVentaDTO dto) {
        return ResponseEntity.ok(ventaService.registrarVenta(dto));
    }

    /** Sin fecha trae todas, de la más reciente a la más antigua. */
    @GetMapping
    public ResponseEntity<Page<VentaResponseDTO>> listar(
            @RequestParam(required = false) LocalDate fecha,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(ventaService.listar(fecha, pageable));
    }

    @PostMapping("/{id}/anular")
    public ResponseEntity<VentaResponseDTO> anular(@PathVariable Long id, @Valid @RequestBody AnularVentaDTO dto) {
        return ResponseEntity.ok(ventaService.anular(id, dto.getMotivo()));
    }

    @PostMapping("/{id}/devolver")
    public ResponseEntity<VentaResponseDTO> devolver(@PathVariable Long id, @Valid @RequestBody DevolverProductoDTO dto) {
        return ResponseEntity.ok(ventaService.devolver(id, dto));
    }
}
