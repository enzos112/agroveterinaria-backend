package com.agroveterinaria.gestion.dto.response;

import lombok.Data;

@Data
public class ProveedorResponseDTO {
    private Long id;
    private String nombreEmpresa;
    private String ruc;
    private String telefono;
    private String email;
    private String direccion;
    private String contacto;
}