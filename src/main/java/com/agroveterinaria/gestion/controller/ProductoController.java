package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.dto.request.CrearProductoDTO;
import com.agroveterinaria.gestion.dto.request.CrearVarianteDTO;
import com.agroveterinaria.gestion.dto.request.VenderSueltoDTO;
import com.agroveterinaria.gestion.dto.response.ProductoResponseDTO;
import com.agroveterinaria.gestion.service.ProductoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;

    @GetMapping
    public ResponseEntity<Page<ProductoResponseDTO>> listarPaginado(
            @PageableDefault(size = 10, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(productoService.listarPaginado(pageable));
    }
    // -------------------------------------------------------------------

    @GetMapping("/buscar")
    public ResponseEntity<List<ProductoResponseDTO>> buscar(@RequestParam String termino) {
        return ResponseEntity.ok(productoService.buscarPorNombre(termino));
    }

    @PostMapping
    public ResponseEntity<ProductoResponseDTO> crearProducto(@Valid @RequestBody CrearProductoDTO dto) {
        return ResponseEntity.ok(productoService.registrarProducto(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductoResponseDTO> actualizarProducto(@PathVariable Long id, @Valid @RequestBody CrearProductoDTO dto) {
        return ResponseEntity.ok(productoService.actualizarProducto(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        productoService.eliminarProducto(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/variantes")
    public ResponseEntity<ProductoResponseDTO> agregarVariante(@Valid @RequestBody CrearVarianteDTO dto) {
        return ResponseEntity.ok(productoService.agregarVariante(dto));
    }

    @PutMapping("/variantes/{id}")
    public ResponseEntity<ProductoResponseDTO> actualizarVariante(@PathVariable Long id, @Valid @RequestBody CrearVarianteDTO dto) {
        return ResponseEntity.ok(productoService.actualizarVariante(id, dto));
    }

    @PostMapping("/{id}/suelto")
    public ResponseEntity<ProductoResponseDTO> venderSuelto(@PathVariable Long id, @Valid @RequestBody VenderSueltoDTO dto) {
        return ResponseEntity.ok(productoService.venderSuelto(id, dto));
    }

    @PostMapping("/abrir/{varianteId}")
    public ResponseEntity<ProductoResponseDTO> abrirUnidad(@PathVariable Long varianteId) {
        return ResponseEntity.ok(productoService.abrirUnidad(varianteId));
    }

    @PostMapping("/lotes")
    public ResponseEntity<ProductoResponseDTO> agregarLote(@Valid @RequestBody AgregarStockLoteDTO dto) {
        return ResponseEntity.ok(productoService.agregarLote(dto));
    }

    @PutMapping("/lotes/{id}")
    public ResponseEntity<ProductoResponseDTO> corregirLote(@PathVariable Long id, @Valid @RequestBody CorregirLoteDTO dto) {
        return ResponseEntity.ok(productoService.corregirLote(id, dto));
    }
}
