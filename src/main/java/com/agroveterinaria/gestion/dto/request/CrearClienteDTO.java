package com.agroveterinaria.gestion.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CrearClienteDTO {

    @NotNull(message = "El nombre del cliente es obligatorio")
    @Pattern(regexp = "^(?=.*[a-zA-ZñÑáéíóúüÁÉÍÓÚÜ])[a-zA-ZñÑáéíóúüÁÉÍÓÚÜ0-9 .,&'/()-]{3,100}$",
            message = "El nombre debe tener de 3 a 100 caracteres y al menos una letra; solo acepta letras, números, espacios y . , & ' - / ( )")
    private String nombreCompleto;

    @Pattern(regexp = "^(?!.*(\\d)\\1{3})9\\d{8}$",
            message = "Número inválido: Debe empezar con 9, tener 9 dígitos y no tener 4 números iguales seguidos")
    private String telefono;

    @PositiveOrZero(message = "El límite de crédito no puede ser negativo")
    @Max(value = 5000, message = "Por seguridad, el límite de crédito no puede superar los S/ 5,000")
    private BigDecimal limiteCredito;
}