package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

/** Lo que respondió el proveedor. Cantidad 0: no tiene ese producto, y entonces no lleva precio. */
public record ConfirmarOrdenRequest(@NotEmpty(message = "Faltan las cantidades") @Valid List<@NotNull Linea> detalles) {

    public record Linea(
            @NotNull(message = "Falta el producto") Long varianteId,
            @NotNull(message = "Escribe la cantidad") @PositiveOrZero(message = "La cantidad no puede ser negativa")
            @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal cantidad,
            @Positive(message = "El precio debe ser mayor que 0")
            @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal costoUnitario) {}
}
