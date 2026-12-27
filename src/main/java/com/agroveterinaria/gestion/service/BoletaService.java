package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.LineaBoletaRequest;
import com.agroveterinaria.gestion.dto.response.CompraDetalleDTO;
import com.agroveterinaria.gestion.model.BoletaCompra;
import com.agroveterinaria.gestion.reporte.ReporteTablas;

import java.util.List;

/** Compara lo registrado al recibir con lo que se pidió y con la boleta del proveedor. */
public interface BoletaService {
    CompraDetalleDTO ver(Long compraId);
    /** Guarda el PDF y propone a qué producto corresponde cada renglón. Reemplaza la boleta anterior. */
    CompraDetalleDTO subir(Long compraId, String nombre, byte[] pdf);
    /** Guarda la revisión de la persona y recuerda cómo llama ese proveedor a cada producto. */
    CompraDetalleDTO guardarLineas(Long compraId, List<LineaBoletaRequest> lineas);
    BoletaCompra archivo(Long compraId);
    ReporteTablas documento(Long compraId);
}
