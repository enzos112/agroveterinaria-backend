package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;

/** De qué lote salió lo que el cliente todavía tiene: al devolver, vuelve al mismo lote y conserva su vencimiento. */
@Data
@Entity
@Table(name = "salidas_lote")
public class SalidaLote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "detalle_venta_id", nullable = false)
    private DetalleVenta detalle;

    @ManyToOne
    @JoinColumn(name = "lote_id", nullable = false)
    private LoteProducto lote;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;
}
