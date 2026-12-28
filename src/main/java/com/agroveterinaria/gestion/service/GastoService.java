package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.CrearGastoDTO;
import com.agroveterinaria.gestion.dto.response.GastoDTO;
import com.agroveterinaria.gestion.model.Gasto;
import java.util.List;

public interface GastoService {
    Gasto registrarGasto(CrearGastoDTO dto);
    List<GastoDTO> listarGastosRecientes();
}