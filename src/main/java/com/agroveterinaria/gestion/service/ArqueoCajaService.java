package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.AperturaCajaDTO;
import com.agroveterinaria.gestion.dto.request.CierreCajaDTO;
import com.agroveterinaria.gestion.model.ArqueoCaja;
import java.util.Optional;

public interface ArqueoCajaService {
    ArqueoCaja abrirCaja(AperturaCajaDTO dto);
    ArqueoCaja cerrarCaja(CierreCajaDTO dto);
    Optional<ArqueoCaja> obtenerCajaAbierta();
}