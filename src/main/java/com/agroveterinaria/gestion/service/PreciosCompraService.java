package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.response.PreciosCompraDTO;

public interface PreciosCompraService {
    /** proveedorId null: todos. meses: cuántos hacia atrás, contando el actual. */
    PreciosCompraDTO generar(Long varianteId, Long proveedorId, int meses);
}
