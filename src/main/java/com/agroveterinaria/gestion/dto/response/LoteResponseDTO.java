package com.agroveterinaria.gestion.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LoteResponseDTO(Long id, LocalDate fechaVencimiento, BigDecimal stock) {
}
