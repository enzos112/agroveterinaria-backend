package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.model.Cliente;
import com.agroveterinaria.gestion.service.ClienteService;
import com.agroveterinaria.gestion.dto.request.AbonoDTO;
import com.agroveterinaria.gestion.dto.request.CrearClienteDTO;
import com.agroveterinaria.gestion.dto.response.VentaPendienteDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    @GetMapping
    public ResponseEntity<Page<Cliente>> listar(Pageable pageable) {
        return ResponseEntity.ok(clienteService.listarPaginado(pageable));
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<Cliente>> buscar(@RequestParam String termino) {
        return ResponseEntity.ok(clienteService.buscarPorNombreOTelefono(termino));
    }

    @PostMapping
    public ResponseEntity<Cliente> registrar(@Valid @RequestBody CrearClienteDTO dto) {
        Cliente cliente = new Cliente();
        cliente.setNombreCompleto(dto.getNombreCompleto());
        cliente.setTelefono(dto.getTelefono());
        cliente.setLimiteCredito(dto.getLimiteCredito());

        return ResponseEntity.ok(clienteService.guardar(cliente));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Cliente> actualizar(@PathVariable Long id, @RequestBody Cliente cliente) {
        return ResponseEntity.ok(clienteService.actualizar(id, cliente));
    }

    @GetMapping("/{id}/ventas-pendientes")
    public ResponseEntity<List<VentaPendienteDTO>> obtenerVentasPendientes(@PathVariable Long id) {
        return ResponseEntity.ok(clienteService.ventasPendientes(id));
    }

    @PostMapping("/{id}/abono")
    public ResponseEntity<Cliente> registrarAbono(@PathVariable Long id, @Valid @RequestBody AbonoDTO dto) {
        return ResponseEntity.ok(clienteService.registrarAbono(id, dto));
    }
}
