package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class DetalleCompraRequest {
    @NotNull(message = "El producto/variante es obligatorio")
    private Long varianteId;

    @NotNull
    @Positive(message = "La cantidad debe ser mayor a 0")
    private BigDecimal cantidad;

    @Min(value = 0, message = "La bonificación no puede ser negativa")
    private BigDecimal bonificacion = BigDecimal.ZERO; // Opcional, por defecto 0

    @NotNull
    @Positive(message = "El costo unitario es obligatorio")
    private BigDecimal costoUnitario;

    private LocalDate fechaVencimiento;
}