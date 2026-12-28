package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.response.UnidadMedidaResponseDTO;
import com.agroveterinaria.gestion.service.UnidadMedidaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/unidades")
@RequiredArgsConstructor
public class UnidadMedidaController {

    private final UnidadMedidaService unidadService;

    @GetMapping("/todas")
    public ResponseEntity<List<UnidadMedidaResponseDTO>> listarTodas() {
        return ResponseEntity.ok(unidadService.listarTodos());
    }
}
