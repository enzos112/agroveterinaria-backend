package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CambiarContrasenaDTO {

    /** Lo que la pantalla de ingreso acepta; bcrypt solo lee 72 caracteres. */
    public static final String FORMATO = "[\\x21-\\x7E]{8,72}";
    public static final String AYUDA = "Usa 8 caracteres o más, sin tildes ni espacios";

    /** Solo hace falta para cambiar la propia. */
    private String actual;

    @NotNull(message = "La contraseña es obligatoria")
    @Pattern(regexp = FORMATO, message = AYUDA)
    private String nueva;
}
