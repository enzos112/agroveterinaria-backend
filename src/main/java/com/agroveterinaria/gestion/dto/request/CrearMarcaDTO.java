package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CrearMarcaDTO {
    @NotBlank(message = "El nombre de la marca es obligatorio")
    private String nombre;
}