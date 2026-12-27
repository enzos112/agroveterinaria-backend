package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Usuario.Rol;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ActualizarUsuarioDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre puede tener 100 letras como máximo")
    private String nombreCompleto;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;

    @NotNull(message = "Falta indicar si el usuario está activo")
    private Boolean activo;
}
