package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.model.ArqueoCaja;
import java.util.Optional;

public interface ArqueoCajaService {
    ArqueoCaja abrirCaja(ArqueoCaja arqueo);
    ArqueoCaja cerrarCaja(ArqueoCaja arqueo);
    Optional<ArqueoCaja> obtenerCajaAbierta();
}