package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Parte de una venta que el cliente trajo de vuelta. */
@Data
@Entity
@Table(name = "devoluciones")
public class Devolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    @ManyToOne
    @JoinColumn(name = "detalle_venta_id", nullable = false)
    private DetalleVenta detalle;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    /** Lo que bajó el total de la venta: primero cubre lo fiado y el resto se entrega. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false, length = 200)
    private String motivo;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;
}
