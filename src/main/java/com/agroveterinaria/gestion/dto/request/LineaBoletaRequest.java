package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** varianteId null: está en la boleta, pero no es ningún producto de la compra. */
public record LineaBoletaRequest(
        @NotBlank(message = "Escribe el nombre que sale en la boleta") @Size(max = 190, message = "El nombre es demasiado largo") String texto,
        @NotNull(message = "Escribe la cantidad de la boleta") @Positive(message = "La cantidad de la boleta debe ser mayor que 0")
        @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal cantidad,
        @PositiveOrZero(message = "El precio no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo") BigDecimal precio,
        Long varianteId) {}
