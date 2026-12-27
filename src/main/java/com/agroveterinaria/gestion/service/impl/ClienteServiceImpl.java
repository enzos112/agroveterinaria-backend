package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.AbonoDTO;
import com.agroveterinaria.gestion.dto.response.VentaPendienteDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.service.ClienteService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ClienteServiceImpl implements ClienteService {

    private final ClienteRepository clienteRepository;
    private final VentaRepository ventaRepository;
    private final PagoVentaRepository pagoVentaRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    public Page<Cliente> listarPaginado(Pageable pageable) {
        return clienteRepository.findAll(pageable);
    }

    @Override
    public List<Cliente> buscarPorNombreOTelefono(String termino) {
        return clienteRepository.findByNombreCompletoContainingIgnoreCaseOrTelefonoContaining(termino, termino);
    }

    @Override
    @Transactional
    public Cliente guardar(Cliente cliente) {
        if (cliente.getDeudaActual() == null) {
            cliente.setDeudaActual(BigDecimal.ZERO);
        }
        if (cliente.getLimiteCredito() == null) {
            cliente.setLimiteCredito(BigDecimal.ZERO);
        }
        validarLimite(BigDecimal.ZERO, cliente.getLimiteCredito());
        return clienteRepository.save(cliente);
    }

    @Override
    @Transactional
    public Cliente actualizar(Long id, Cliente datos) {
        Cliente clienteExistente = clienteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cliente no encontrado"));

        if (datos.getLimiteCredito() != null) {
            validarLimite(clienteExistente.getLimiteCredito(), datos.getLimiteCredito());
            clienteExistente.setLimiteCredito(datos.getLimiteCredito());
        }
        clienteExistente.setNombreCompleto(datos.getNombreCompleto());
        clienteExistente.setTelefono(datos.getTelefono());

        return clienteRepository.save(clienteExistente);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        clienteRepository.deleteById(id);
    }

    @Override
    public List<VentaPendienteDTO> ventasPendientes(Long id) {
        return ventaRepository.findByClienteIdAndEstadoOrderByIdAsc(id, Venta.EstadoVenta.PENDIENTE_PAGO).stream()
                .map(v -> new VentaPendienteDTO(v.getId(), v.getFechaVenta(), v.getTotalVenta(), saldo(v)))
                .toList();
    }

    /** El abono paga primero las ventas más antiguas y entra a la caja abierta. */
    @Override
    @Transactional
    public Cliente registrarAbono(Long id, AbonoDTO dto) {
        dto.getMetodoPago().validarCobro();
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cliente no encontrado"));
        ArqueoCaja caja = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("La caja está cerrada. Ábrela para recibir abonos."));
        if (dto.getMonto().compareTo(cliente.getDeudaActual()) > 0) {
            throw new IllegalArgumentException("El abono supera la deuda, que es de S/ " + cliente.getDeudaActual() + ".");
        }

        BigDecimal resto = dto.getMonto();
        for (Venta venta : ventaRepository.findByClienteIdAndEstadoOrderByIdAsc(id, Venta.EstadoVenta.PENDIENTE_PAGO)) {
            if (resto.signum() == 0) break;
            BigDecimal saldo = saldo(venta);
            BigDecimal parte = saldo.min(resto);
            PagoVenta pago = new PagoVenta();
            pago.setVenta(venta);
            pago.setMonto(parte);
            pago.setMetodoPago(dto.getMetodoPago());
            pago.setFechaPago(LocalDateTime.now());
            pagoVentaRepository.save(pago);
            if (parte.compareTo(saldo) == 0) venta.setEstado(Venta.EstadoVenta.PAGADO);
            resto = resto.subtract(parte);
        }
        if (resto.signum() > 0) {
            throw new IllegalArgumentException("La deuda no coincide con las ventas por cobrar. No se registró el abono.");
        }

        cliente.setDeudaActual(cliente.getDeudaActual().subtract(dto.getMonto()));
        caja.cobrar(dto.getMetodoPago(), dto.getMonto());
        return cliente;
    }

    /** Quien vende no puede decidir cuánto se fía. */
    private void validarLimite(BigDecimal actual, BigDecimal nuevo) {
        boolean esAdmin = SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        BigDecimal antes = actual != null ? actual : BigDecimal.ZERO;
        if (!esAdmin && antes.compareTo(nuevo) != 0) {
            throw new IllegalArgumentException("Solo el administrador puede cambiar el límite de crédito.");
        }
    }

    private BigDecimal saldo(Venta venta) {
        return venta.getTotalVenta().subtract(pagoVentaRepository.sumarPagado(venta.getId()));
    }
}
