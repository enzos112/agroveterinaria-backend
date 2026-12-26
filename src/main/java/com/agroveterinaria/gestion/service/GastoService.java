package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.model.Gasto;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface GastoService {
    Gasto registrarGasto(Gasto gasto);
    List<Gasto> listarGastosRecientes();
    BigDecimal obtenerTotalGastosEnRango(LocalDateTime inicio, LocalDateTime fin);
}