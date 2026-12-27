package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CierreCajaDTO {
    @NotNull(message = "El efectivo contado es obligatorio")
    @PositiveOrZero(message = "El efectivo contado no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo en el efectivo contado")
    private BigDecimal saldoRealEfectivo;

    private String justificacionDiferencia; // obligatoria si hay diferencia
}