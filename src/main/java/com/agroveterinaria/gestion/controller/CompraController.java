package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.RevisarBoletaRequest;
import com.agroveterinaria.gestion.dto.response.CompraDetalleDTO;
import com.agroveterinaria.gestion.model.BoletaCompra;
import com.agroveterinaria.gestion.reporte.TablasPdf;
import com.agroveterinaria.gestion.repository.DetalleCompraRepository;
import com.agroveterinaria.gestion.service.BoletaService;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import com.agroveterinaria.gestion.dto.request.RegistrarCompraDTO;
import com.agroveterinaria.gestion.dto.response.CompraRegistradaDTO;
import com.agroveterinaria.gestion.dto.response.CompraPorPagarDTO;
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
    private final BoletaService boletaService;
    private final DetalleCompraRepository detalleRepository;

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
    public ResponseEntity<CompraRegistradaDTO> registrarCompra(@Valid @RequestBody RegistrarCompraDTO dto) {
        return ResponseEntity.ok(compraService.registrarCompra(dto));
    }

    @GetMapping("/vendido-por-proveedor")
    public List<DetalleCompraRepository.Vendido> vendidoPorProveedor() {
        return detalleRepository.vendidoPorProveedor();
    }

    @GetMapping("/{id}")
    public CompraDetalleDTO ver(@PathVariable Long id) {
        return boletaService.ver(id);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return ReporteController.archivo(new TablasPdf(boletaService.documento(id)).generar(), MediaType.APPLICATION_PDF_VALUE, "compra_" + id + ".pdf");
    }

    @GetMapping("/{id}/boleta")
    public ResponseEntity<byte[]> boleta(@PathVariable Long id) {
        BoletaCompra boleta = boletaService.archivo(id);
        return ReporteController.archivo(boleta.getContenido(), MediaType.APPLICATION_PDF_VALUE, "boleta_" + id + ".pdf");
    }

    @PostMapping("/{id}/boleta")
    public CompraDetalleDTO subirBoleta(@PathVariable Long id, @RequestParam MultipartFile archivo) throws IOException {
        return boletaService.subir(id, archivo.getOriginalFilename(), archivo.getBytes());
    }

    @PutMapping("/{id}/boleta/lineas")
    public CompraDetalleDTO guardarLineas(@PathVariable Long id, @Valid @RequestBody RevisarBoletaRequest dto) {
        return boletaService.guardarLineas(id, dto.lineas());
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

    @PostMapping("/deudas/{proveedorId}/pagos")
    public void pagarDeudas(@PathVariable Long proveedorId, @Valid @RequestBody PagoCompraRequest dto) {
        compraService.pagarDeudas(proveedorId, dto);
    }

    @GetMapping("/deudas/{proveedorId}")
    public List<CompraPorPagarDTO> porPagarA(@PathVariable Long proveedorId) {
        return compraService.porPagarA(proveedorId);
    }
}