package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.AperturaCajaDTO;
import com.agroveterinaria.gestion.dto.request.CierreCajaDTO;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.repository.ArqueoCajaRepository;
import com.agroveterinaria.gestion.service.ArqueoCajaService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ArqueoCajaServiceImpl implements ArqueoCajaService {

    private static final String YA_ABIERTA = "Ya existe una caja abierta. Debe cerrarla antes de abrir una nueva.";

    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    @Transactional
    public ArqueoCaja abrirCaja(AperturaCajaDTO dto) {
        Optional<ArqueoCaja> abierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        if (abierta.isPresent()) {
            throw new IllegalArgumentException(YA_ABIERTA);
        }

        ArqueoCaja arqueo = new ArqueoCaja();
        arqueo.setFechaApertura(LocalDateTime.now());
        arqueo.setEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        arqueo.setSaldoInicialEfectivo(dto.getSaldoInicialEfectivo());
        arqueo.setSaldoEsperadoEfectivo(dto.getSaldoInicialEfectivo());
        arqueo.setSaldoEsperadoDigital(BigDecimal.ZERO);
        arqueo.setPagadoProveedores(BigDecimal.ZERO);

        try {
            return arqueoCajaRepository.saveAndFlush(arqueo);
        } catch (DataIntegrityViolationException e) {
            // Otra persona la abrió en ese mismo instante: lo impide la base, no la revisión de arriba
            throw new IllegalArgumentException(YA_ABIERTA);
        }
    }

    @Override
    @Transactional
    public ArqueoCaja cerrarCaja(CierreCajaDTO dto) {
        ArqueoCaja caja = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new IllegalArgumentException("No hay una caja abierta para cerrar."));

        BigDecimal saldoReal = dto.getSaldoRealEfectivo();
        BigDecimal diferencia = saldoReal.subtract(caja.getSaldoEsperadoEfectivo());
        String motivo = dto.getJustificacionDiferencia();
        if (diferencia.signum() != 0 && (motivo == null || motivo.isBlank())) {
            throw new IllegalArgumentException("La caja no cuadra. Escribe el motivo de la diferencia.");
        }

        caja.setSaldoRealEfectivo(saldoReal);
        caja.setDiferencia(diferencia);
        caja.setJustificacionDiferencia(motivo);

        caja.setFechaCierre(LocalDateTime.now());
        caja.setEstado(ArqueoCaja.EstadoCaja.CERRADA);

        return arqueoCajaRepository.save(caja);
    }

    @Override
    public Optional<ArqueoCaja> obtenerCajaAbierta() {
        return arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA);
    }
}