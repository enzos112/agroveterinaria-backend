package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.model.ArqueoCaja;
import com.agroveterinaria.gestion.repository.ArqueoCajaRepository;
import com.agroveterinaria.gestion.service.ArqueoCajaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ArqueoCajaServiceImpl implements ArqueoCajaService {

    private final ArqueoCajaRepository arqueoCajaRepository;

    @Override
    @Transactional
    public ArqueoCaja abrirCaja(ArqueoCaja arqueo) {
        Optional<ArqueoCaja> abierta = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        if (abierta.isPresent()) {
            throw new RuntimeException("Ya existe una caja abierta. Debe cerrarla antes de abrir una nueva.");
        }

        arqueo.setFechaApertura(LocalDateTime.now());
        arqueo.setEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        arqueo.setSaldoEsperadoEfectivo(arqueo.getSaldoInicialEfectivo());
        arqueo.setSaldoEsperadoDigital(BigDecimal.ZERO);
        arqueo.setPagadoProveedores(BigDecimal.ZERO);

        return arqueoCajaRepository.save(arqueo);
    }

    @Override
    @Transactional
    public ArqueoCaja cerrarCaja(ArqueoCaja datosCierre) {
        ArqueoCaja caja = arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA)
                .orElseThrow(() -> new RuntimeException("No hay una caja abierta para cerrar."));

        BigDecimal saldoReal = datosCierre.getSaldoRealEfectivo();
        BigDecimal saldoEsperado = caja.getSaldoEsperadoEfectivo();

        caja.setSaldoRealEfectivo(saldoReal);
        caja.setDiferencia(saldoReal.subtract(saldoEsperado));
        caja.setJustificacionDiferencia(datosCierre.getJustificacionDiferencia());

        caja.setFechaCierre(LocalDateTime.now());
        caja.setEstado(ArqueoCaja.EstadoCaja.CERRADA);

        return arqueoCajaRepository.save(caja);
    }

    @Override
    public Optional<ArqueoCaja> obtenerCajaAbierta() {
        return arqueoCajaRepository.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA);
    }
}