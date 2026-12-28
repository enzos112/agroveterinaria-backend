package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.CrearGastoDTO;
import com.agroveterinaria.gestion.dto.response.GastoDTO;
import com.agroveterinaria.gestion.model.Gasto;
import com.agroveterinaria.gestion.service.GastoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/gastos")
@RequiredArgsConstructor
public class GastoController {

    private final GastoService gastoService;

    @PostMapping
    public ResponseEntity<Gasto> crearGasto(@Valid @RequestBody CrearGastoDTO dto) {
        return ResponseEntity.ok(gastoService.registrarGasto(dto));
    }

    @GetMapping
    public ResponseEntity<List<GastoDTO>> listar() {
        return ResponseEntity.ok(gastoService.listarGastosRecientes());
    }
}