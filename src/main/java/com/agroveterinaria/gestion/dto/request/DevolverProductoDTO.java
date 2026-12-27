package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class DevolverProductoDTO {

    @NotNull(message = "Falta elegir el producto a devolver")
    private Long detalleId;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo")
    private BigDecimal cantidad;

    /** Lo ya devuelto que mostraba la pantalla: evita devolver dos veces si se repite el envío. */
    @NotNull(message = "Falta lo ya devuelto que mostraba la pantalla")
    private BigDecimal devueltaVista;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 200, message = "Usa 200 letras como máximo")
    private String motivo;
}
