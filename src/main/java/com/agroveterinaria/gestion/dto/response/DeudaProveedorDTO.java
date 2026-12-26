package com.agroveterinaria.gestion.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class DeudaProveedorDTO {
    private Long proveedorId;
    private String nombreEmpresa;
    private BigDecimal totalDeuda;
}