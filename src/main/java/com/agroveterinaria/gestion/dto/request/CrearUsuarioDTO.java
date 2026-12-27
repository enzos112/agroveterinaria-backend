package com.agroveterinaria.gestion.dto.request;

import com.agroveterinaria.gestion.model.Usuario.Rol;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CrearUsuarioDTO {

    @NotNull(message = "El usuario es obligatorio")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,50}", message = "Usa de 3 a 50 letras sin tilde o números, sin espacios")
    private String nombreUsuario;

    @NotNull(message = "La contraseña es obligatoria")
    @Pattern(regexp = CambiarContrasenaDTO.FORMATO, message = CambiarContrasenaDTO.AYUDA)
    private String contrasena;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre puede tener 100 letras como máximo")
    private String nombreCompleto;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;
}
