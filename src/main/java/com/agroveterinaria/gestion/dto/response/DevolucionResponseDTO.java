package com.agroveterinaria.gestion.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DevolucionResponseDTO(LocalDateTime fecha, String nombreItem, BigDecimal cantidad, BigDecimal monto,
                                    String motivo, String nombreUsuario) {
}
