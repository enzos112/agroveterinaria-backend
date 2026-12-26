package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.reporte.Reporte;

import java.time.LocalDate;

public interface ReporteService {
    Reporte generar(LocalDate desde, LocalDate hasta);
}
