package com.agroveterinaria.gestion.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "compras")
public class Compra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Dos pagos a la vez no pueden pisarse: el segundo falla. */
    @Version
    @JsonIgnore
    private long version;

    @ManyToOne
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @Column(length = 50)
    private String numeroDocumento;

    @NotNull
    private LocalDate fechaCompra;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal costoTotalProductos;

    @PositiveOrZero
    @Column(precision = 10, scale = 2)
    private BigDecimal costoFlete = BigDecimal.ZERO;

    @PositiveOrZero
    @Column(precision = 10, scale = 2)
    private BigDecimal montoPagado = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPagoCompra estadoPago;

    /** La orden con la que se pidió, si hubo una. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_id", unique = true)
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private OrdenCompra orden;

    /** Cuándo se terminó de comparar con la boleta del proveedor. */
    private LocalDateTime boletaRevisada;

    public BigDecimal deuda() {
        return montoPagado == null ? costoTotalProductos : costoTotalProductos.subtract(montoPagado);
    }

    public enum EstadoPagoCompra {
        PAGADO, DEUDA, PARCIAL
    }

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private MetodoPago metodoPago;

    public enum MetodoPago {
        EFECTIVO, YAPE, PLIN, TRANSFERENCIA, DEPOSITO, CREDITO
    }
}