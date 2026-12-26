package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
@Entity
@Table(name = "proveedores")
public class Proveedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El nombre de la empresa es obligatorio")
    @Column(nullable = false, length = 100)
    private String nombreEmpresa;

    @NotBlank(message = "El RUC/DNI es obligatorio")
    @Pattern(regexp = "^(\\d{8}|\\d{11})$", message = "El RUC/DNI debe tener 8 u 11 dígitos numéricos")
    @Column(unique = true, length = 11, nullable = false)
    private String ruc;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "^9(?!.*(\\d)\\1{4})\\d{8}$", message = "Celular inválido: Debe empezar con 9, tener 9 dígitos y no repetir más de 4 números seguidos")
    @Column(length = 9)
    private String telefono;

    @Email(message = "Formato de correo inválido")
    @Column(length = 100)
    private String email;

    @Column(length = 200)
    private String direccion;

    @Column(length = 100)
    private String contacto;
}