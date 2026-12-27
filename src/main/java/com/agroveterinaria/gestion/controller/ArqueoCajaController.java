package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.AperturaCajaDTO;
import com.agroveterinaria.gestion.dto.request.CierreCajaDTO;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.service.ArqueoCajaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/arqueos")
@RequiredArgsConstructor
public class ArqueoCajaController {

    private final ArqueoCajaService arqueoCajaService;

    @GetMapping("/estado")
    public ResponseEntity<ArqueoCaja> obtenerEstado() {
        return arqueoCajaService.obtenerCajaAbierta()
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/abrir")
    public ResponseEntity<ArqueoCaja> abrir(@Valid @RequestBody AperturaCajaDTO dto) {
        return ResponseEntity.ok(arqueoCajaService.abrirCaja(dto));
    }

    @PostMapping("/cerrar")
    public ResponseEntity<ArqueoCaja> cerrar(@Valid @RequestBody CierreCajaDTO dto) {
        return ResponseEntity.ok(arqueoCajaService.cerrarCaja(dto));
    }
}