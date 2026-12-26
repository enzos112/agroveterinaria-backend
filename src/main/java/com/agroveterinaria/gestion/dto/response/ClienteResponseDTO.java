package com.agroveterinaria.gestion.dto.response;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ClienteResponseDTO {
    private Long id;
    private String nombreCompleto;
    private String telefono;
    private BigDecimal deudaActual;
    private BigDecimal limiteCredito;
}