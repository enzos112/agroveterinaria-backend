package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.ConfirmarOrdenRequest;
import com.agroveterinaria.gestion.dto.request.OrdenCompraRequest;
import com.agroveterinaria.gestion.dto.request.PagoOrdenRequest;
import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.OrdenCompra;
import com.agroveterinaria.gestion.reporte.OrdenPdf;
import com.agroveterinaria.gestion.service.OrdenCompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ordenes")
@RequiredArgsConstructor
public class OrdenCompraController {

    private final OrdenCompraService ordenService;

    @GetMapping
    public Page<OrdenCompraDTO> listar(@RequestParam(required = false) Boolean cotizacion, @RequestParam(required = false) OrdenCompra.Estado estado,
                                       @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ordenService.listar(cotizacion, estado, pageable);
    }

    @GetMapping("/{id}")
    public OrdenCompraDTO ver(@PathVariable Long id) {
        return ordenService.ver(id);
    }

    @PostMapping
    public OrdenCompraDTO crear(@Valid @RequestBody OrdenCompraRequest dto) {
        return ordenService.crear(dto);
    }

    @PutMapping("/{id}")
    public OrdenCompraDTO modificar(@PathVariable Long id, @Valid @RequestBody OrdenCompraRequest dto) {
        return ordenService.modificar(id, dto);
    }

    @PostMapping("/{id}/confirmar")
    public OrdenCompraDTO confirmar(@PathVariable Long id, @Valid @RequestBody ConfirmarOrdenRequest dto) {
        return ordenService.confirmar(id, dto);
    }

    @PostMapping("/{id}/anular")
    public OrdenCompraDTO anular(@PathVariable Long id) {
        return ordenService.anular(id);
    }

    @PostMapping("/{id}/pago")
    public OrdenCompraDTO pagar(@PathVariable Long id, @Valid @RequestBody PagoOrdenRequest dto) {
        return ordenService.pagar(id, dto);
    }

    @PostMapping("/{id}/pago/anular")
    public OrdenCompraDTO anularPago(@PathVariable Long id) {
        return ordenService.anularPago(id);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return ReporteController.archivo(new OrdenPdf(ordenService.ver(id)).generar(), MediaType.APPLICATION_PDF_VALUE, "orden_" + id + ".pdf");
    }
}
