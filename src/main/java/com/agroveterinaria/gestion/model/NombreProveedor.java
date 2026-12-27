package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Cómo llama cada proveedor a un producto. Se aprende al guardar una revisión de su boleta. */
@Getter
@Setter
@Entity
@Table(name = "nombres_proveedor", uniqueConstraints = @UniqueConstraint(columnNames = {"proveedor_id", "texto"}))
public class NombreProveedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    /** Normalizado con LectorBoleta.normalizar. */
    @Column(nullable = false, length = 190)
    private String texto;

    @ManyToOne(optional = false)
    @JoinColumn(name = "variante_id", nullable = false)
    private VarianteProducto variante;
}
