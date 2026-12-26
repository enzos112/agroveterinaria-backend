package com.agroveterinaria.gestion.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VentaPendienteDTO(Long id, LocalDateTime fechaVenta, BigDecimal totalVenta, BigDecimal saldo) {
}
