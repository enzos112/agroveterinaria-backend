package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;

@Data
@Entity
@Table(name = "detalles_venta")
public class DetalleVenta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    @ManyToOne
    @JoinColumn(name = "variante_id")
    private VarianteProducto variante;

    @ManyToOne
    @JoinColumn(name = "servicio_id")
    private Servicio servicio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoItem tipoItem;

    @NotNull
    @Positive
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    @ColumnDefault("0")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidadDevuelta = BigDecimal.ZERO;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUnitarioVenta;

    /** El precio normal al venderlo: la diferencia con lo cobrado es el descuento. Vacío en los servicios y en las ventas anteriores a este dato. */
    @Column(precision = 10, scale = 2)
    private BigDecimal precioLista;

    /** Lo que costaba al venderlo. Vacío en los servicios y en las ventas anteriores a este dato. */
    @Column(precision = 10, scale = 2)
    private BigDecimal costoUnitario;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal; // sin lo devuelto

    /** Salió de un lote ya vencido, con precio rebajado. */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean vencido;

    @Enumerated(EnumType.STRING)
    private TipoPrecio tipoPrecioAplicado; // PUBLICO, MAYORISTA, NEGOCIADO

    /** Lo que el cliente todavía tiene. */
    public BigDecimal restante() {
        return cantidad.subtract(cantidadDevuelta);
    }

    public enum TipoItem { PRODUCTO, SERVICIO }
    public enum TipoPrecio { PUBLICO, MAYORISTA, NEGOCIADO }
}