package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Nace como cotización, sin precios. Cuando el proveedor responde cuánto manda y a qué precio, pasa a ser orden de compra; al llegar se registra como compra. */
@Getter
@Setter
@Entity
@Table(name = "ordenes_compra")
public class OrdenCompra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dos llegadas a la vez no pueden usar la misma orden: la segunda falla. */
    @Version
    private long version;

    @ManyToOne(optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @Column(nullable = false)
    private LocalDate fecha;

    /** El día que pasó de cotización a orden de compra; null mientras se cotiza. */
    private LocalDate fechaConfirmacion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado = Estado.PENDIENTE;

    /** Lo que se le pagó por adelantado, antes de que llegue el pedido; null si nada. Al llegar pasa a ser un pago de la compra. */
    @Column(precision = 10, scale = 2)
    private BigDecimal montoPagado;

    private LocalDateTime fechaPago;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PagoProveedor.MetodoPagoProveedor metodoPago;

    @Column(length = 300)
    private String nota;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "orden", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DetalleOrden> detalles = new ArrayList<>();

    public enum Estado { PENDIENTE, CONFIRMADA, RECIBIDA, ANULADA }
}
