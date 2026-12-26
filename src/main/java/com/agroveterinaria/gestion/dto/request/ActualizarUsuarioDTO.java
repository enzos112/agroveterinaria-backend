package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Usuario.Rol;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ActualizarUsuarioDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    private String nombreCompleto;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;

    @NotNull
    private Boolean activo;
}
