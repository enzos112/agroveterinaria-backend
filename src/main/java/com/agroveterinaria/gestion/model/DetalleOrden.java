package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "detalles_orden")
public class DetalleOrden {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_id", nullable = false)
    private OrdenCompra orden;

    @ManyToOne(optional = false)
    @JoinColumn(name = "variante_id", nullable = false)
    private VarianteProducto variante;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    /** Lo que el proveedor dijo que manda: null hasta que confirma, 0 si no tiene. */
    @Column(precision = 10, scale = 2)
    private BigDecimal cantidadConfirmada;

    /** El precio que dio el proveedor: null mientras se cotiza o si no tiene. */
    @Column(precision = 10, scale = 2)
    private BigDecimal costoUnitario;

    public BigDecimal esperada() {
        return cantidadConfirmada != null ? cantidadConfirmada : cantidad;
    }
}
