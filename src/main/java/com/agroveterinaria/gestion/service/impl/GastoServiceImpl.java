package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.CrearGastoDTO;
import com.agroveterinaria.gestion.dto.response.GastoDTO;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.model.Gasto;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.ArqueoCajaRepository;
import com.agroveterinaria.gestion.repository.CompraRepository;
import com.agroveterinaria.gestion.repository.GastoRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.service.GastoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class GastoServiceImpl implements GastoService {

    private final GastoRepository gastoRepository;
    private final CompraRepository compraRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional
    public Gasto registrarGasto(CrearGastoDTO dto) {
        // 1. Obtener usuario del contexto de seguridad (JWT)
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario usuario = usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        // 2. Validar que la caja esté abierta
        ArqueoCaja cajaAbierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("No se puede registrar un gasto sin abrir caja."));

        // 3. Descontar del efectivo de la caja abierta
        if (cajaAbierta.getSaldoEsperadoEfectivo().compareTo(dto.getMonto()) < 0) {
            throw new IllegalArgumentException("Saldo insuficiente en caja para cubrir este gasto.");
        }

        cajaAbierta.setSaldoEsperadoEfectivo(cajaAbierta.getSaldoEsperadoEfectivo().subtract(dto.getMonto()));
        arqueoCajaRepository.save(cajaAbierta);

        // 4. Guardar gasto
        Gasto gasto = new Gasto();
        gasto.setDescripcion(dto.getDescripcion());
        gasto.setMonto(dto.getMonto());
        gasto.setCategoria(dto.getCategoria() != null ? dto.getCategoria() : Gasto.CategoriaGasto.OTROS);
        gasto.setUsuario(usuario);
        return gastoRepository.save(gasto);
    }

    @Override
    public List<GastoDTO> listarGastosRecientes() {
        // El flete se lee de la compra y no se guarda otra vez: la ganancia ya lo resta desde ahí
        return Stream.concat(gastoRepository.findAll().stream().map(GastoDTO::de), compraRepository.findByCostoFleteGreaterThan(BigDecimal.ZERO).stream().map(GastoDTO::flete))
                .sorted(Comparator.comparing(GastoDTO::fecha).reversed()).toList();
    }
}