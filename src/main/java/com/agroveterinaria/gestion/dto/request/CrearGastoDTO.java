package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CrearGastoDTO {
    @NotBlank(message = "La descripción es obligatoria")
    @Size(max = 255, message = "La descripción puede tener 255 letras como máximo")
    private String descripcion;

    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El monto debe ser mayor a 0")
    @Digits(integer = 8, fraction = 2, message = "Usa 2 decimales como máximo en el monto")
    private BigDecimal monto;

    private CategoriaGasto categoria; // sin categoría va a OTROS
}
