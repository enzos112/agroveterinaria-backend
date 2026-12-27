package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** El PDF que manda el proveedor. Va aparte de Compra para no cargar el archivo en cada listado. */
@Getter
@Setter
@Entity
@Table(name = "boletas_compra")
public class BoletaCompra {
    /** El mismo id de la compra: una boleta por compra. */
    @Id
    private Long compraId;

    @Column(nullable = false, length = 200)
    private String nombre;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] contenido;
}
