package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class AperturaCajaDTO {
    @NotNull(message = "El efectivo inicial es obligatorio")
    @PositiveOrZero(message = "El efectivo inicial no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo en el efectivo inicial")
    private BigDecimal saldoInicialEfectivo;
}
