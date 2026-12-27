package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record OrdenCompraRequest(
        @NotNull(message = "Elige el proveedor") Long proveedorId,
        @Size(max = 300, message = "La nota admite 300 letras como máximo") String nota,
        @NotEmpty(message = "Elige al menos un producto") @Valid List<@NotNull Linea> detalles) {

    public record Linea(
            @NotNull(message = "Falta el producto") Long varianteId,
            @NotNull(message = "Escribe la cantidad") @PositiveOrZero(message = "La cantidad no puede ser negativa")
            @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal cantidad) {}
}
