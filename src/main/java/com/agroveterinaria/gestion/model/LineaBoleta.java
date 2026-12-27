package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Un renglón de la boleta del proveedor y a qué producto del sistema corresponde. */
@Getter
@Setter
@Entity
@Table(name = "lineas_boleta")
public class LineaBoleta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compra_id", nullable = false)
    private Compra compra;

    @Column(nullable = false, length = 190)
    private String texto;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    @Column(precision = 10, scale = 2)
    private BigDecimal precio;

    /** null: está en la boleta, pero no corresponde a ningún producto de la compra. */
    @ManyToOne
    @JoinColumn(name = "variante_id")
    private VarianteProducto variante;
}
