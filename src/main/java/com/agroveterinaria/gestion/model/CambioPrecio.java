package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cómo quedaron el costo y el precio de venta de una presentación cada vez que alguno cambió. */
@Data
@Entity
@Table(name = "cambios_precio")
public class CambioPrecio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variante_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private VarianteProducto variante;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal costo;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioVenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Motivo motivo;

    /** INICIAL: lo que valía cuando se empezó a guardar este historial. */
    public enum Motivo {
        INICIAL, COMPRA, EDICION
    }
}
