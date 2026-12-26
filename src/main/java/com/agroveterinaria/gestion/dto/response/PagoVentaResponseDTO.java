package com.agroveterinaria.gestion.dto.response;

import com.agroveterinaria.gestion.model.PagoVenta.MetodoPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoVentaResponseDTO(LocalDateTime fecha, MetodoPago metodoPago, BigDecimal monto) {
}
