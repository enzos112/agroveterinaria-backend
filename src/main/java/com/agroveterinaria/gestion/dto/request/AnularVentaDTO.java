package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AnularVentaDTO {

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 200, message = "Usa 200 letras como máximo")
    private String motivo;
}
