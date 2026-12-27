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

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal cantidad;

    @Min(value = 0, message = "La bonificación no puede ser negativa")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal bonificacion = BigDecimal.ZERO; // Opcional, por defecto 0

    @NotNull(message = "El costo unitario es obligatorio")
    @Positive(message = "El costo unitario es obligatorio")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal costoUnitario;

    @FutureOrPresent(message = "La fecha de vencimiento ya pasó: elige desde hoy en adelante")
    private LocalDate fechaVencimiento;

    /** Opcional: el nuevo precio de venta al público, si se cambia al comprar. */
    @Positive(message = "El precio de venta debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal precioVenta;
}