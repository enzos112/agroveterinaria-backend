package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CrearProveedorDTO {
    @NotBlank(message = "El nombre de la empresa es obligatorio")
    private String nombreEmpresa;

    @NotBlank(message = "El RUC/DNI es obligatorio")
    @Pattern(regexp = "^(\\d{8}|\\d{11})$", message = "El RUC/DNI debe tener 8 u 11 dígitos numéricos")
    private String ruc;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "^9(?!.*(\\d)\\1{4})\\d{8}$", message = "Celular inválido")
    private String telefono;

    @Email(message = "Formato de correo inválido")
    private String email;

    private String direccion;
    private String contacto;
}