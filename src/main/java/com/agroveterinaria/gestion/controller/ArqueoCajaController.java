package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.service.ArqueoCajaService;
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
    public ResponseEntity<ArqueoCaja> abrir(@RequestBody ArqueoCaja arqueo) {
        return ResponseEntity.ok(arqueoCajaService.abrirCaja(arqueo));
    }

    @PostMapping("/cerrar")
    public ResponseEntity<ArqueoCaja> cerrar(@RequestBody ArqueoCaja arqueo) {
        return ResponseEntity.ok(arqueoCajaService.cerrarCaja(arqueo));
    }
}