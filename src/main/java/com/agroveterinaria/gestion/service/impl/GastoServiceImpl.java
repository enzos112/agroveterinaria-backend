package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.model.Gasto;
import com.agroveterinaria.gestion.model.Usuario;
import com.agroveterinaria.gestion.repository.ArqueoCajaRepository;
import com.agroveterinaria.gestion.repository.GastoRepository;
import com.agroveterinaria.gestion.repository.UsuarioRepository;
import com.agroveterinaria.gestion.service.GastoService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GastoServiceImpl implements GastoService {

    private final GastoRepository gastoRepository;
    private final ArqueoCajaRepository arqueoCajaRepository;
    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional
    public Gasto registrarGasto(Gasto gasto) {
        // 1. Obtener usuario del contexto de seguridad (JWT)
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario usuario = usuarioRepository.findByNombreUsuario(username)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        gasto.setUsuario(usuario);

        // 2. Validar que la caja esté abierta
        ArqueoCaja cajaAbierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new RuntimeException("Error: No se puede registrar un gasto sin abrir caja."));

        // 3. Descontar del efectivo de la caja abierta
        BigDecimal montoGasto = BigDecimal.valueOf(gasto.getMonto());
        if (cajaAbierta.getSaldoEsperadoEfectivo().compareTo(montoGasto) < 0) {
            throw new RuntimeException("Saldo insuficiente en caja para cubrir este gasto.");
        }

        cajaAbierta.setSaldoEsperadoEfectivo(cajaAbierta.getSaldoEsperadoEfectivo().subtract(montoGasto));
        arqueoCajaRepository.save(cajaAbierta);

        // 4. Guardar gasto
        return gastoRepository.save(gasto);
    }

    @Override
    public List<Gasto> listarGastosRecientes() {
        return gastoRepository.findByOrderByFechaDesc();
    }

    @Override
    public BigDecimal obtenerTotalGastosEnRango(LocalDateTime inicio, LocalDateTime fin) {
        return gastoRepository.sumarGastosEntre(inicio, fin);
    }
}