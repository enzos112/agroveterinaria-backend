package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import com.agroveterinaria.gestion.dto.request.PagoCompraRequest;
import com.agroveterinaria.gestion.model.Compra;
import com.agroveterinaria.gestion.model.PagoProveedor;
import com.agroveterinaria.gestion.service.CompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService compraService;

    @GetMapping
    public ResponseEntity<Page<Compra>> listar(
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) Compra.EstadoPagoCompra estadoPago,
            @RequestParam(required = false) LocalDate fechaInicio,
            @RequestParam(required = false) LocalDate fechaFin,
            @PageableDefault(size = 10, sort = "fechaCompra", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(compraService.listarCompras(proveedorId, estadoPago, fechaInicio, fechaFin, pageable));
    }

    @PostMapping
    public ResponseEntity<String> registrarCompra(@Valid @RequestBody RegistrarCompraDTO dto) {
        Compra nuevaCompra = compraService.registrarCompra(dto);
        return ResponseEntity.ok("Compra registrada con éxito. ID: " + nuevaCompra.getId());
    }

    @GetMapping("/{id}/pagos")
    public ResponseEntity<List<PagoProveedor>> listarPagos(@PathVariable Long id) {
        return ResponseEntity.ok(compraService.listarPagos(id));
    }

    @PostMapping("/{id}/pagos")
    public ResponseEntity<Compra> pagar(@PathVariable Long id, @Valid @RequestBody PagoCompraRequest dto) {
        return ResponseEntity.ok(compraService.pagar(id, dto));
    }

    @PostMapping("/{id}/pagos/{pagoId}/anular")
    public ResponseEntity<Compra> anularPago(@PathVariable Long id, @PathVariable Long pagoId) {
        return ResponseEntity.ok(compraService.anularPago(id, pagoId));
    }

    @GetMapping("/deudas")
    public ResponseEntity<List<DeudaProveedorDTO>> obtenerDeudas() {
        return ResponseEntity.ok(compraService.obtenerDeudasPorProveedor());
    }
}