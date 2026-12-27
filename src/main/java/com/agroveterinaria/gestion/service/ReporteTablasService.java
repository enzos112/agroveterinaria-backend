package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.reporte.ReporteTablas;

import java.time.LocalDate;

public interface ReporteTablasService {
    /** tipo: ventas, inventario, ajustes, compras, caja o clientes. Inventario y clientes son de hoy y no usan las fechas. */
    ReporteTablas generar(String tipo, LocalDate desde, LocalDate hasta);
}
