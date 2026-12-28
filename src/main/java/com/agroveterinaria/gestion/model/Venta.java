package com.agroveterinaria.gestion.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Entity
@Table(name = "ventas")
public class Venta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "ventas"})
    private Cliente cliente;

    @NotNull
    private LocalDateTime fechaVenta;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVenta;

    /** Suma de lo rebajado en cada producto, sin lo devuelto. Ya está restado en totalVenta. */
    @PositiveOrZero
    @Column(precision = 10, scale = 2)
    private BigDecimal montoDescuentoGlobal = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVenta estado;

    // Solo si se anuló
    @ManyToOne
    @JoinColumn(name = "anulada_por_id")
    private Usuario anuladaPor;
    private LocalDateTime fechaAnulacion;
    @Column(length = 200)
    private String motivoAnulacion;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL)
    private List<DetalleVenta> detalles;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL)
    private List<PagoVenta> pagos;

    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL)
    private List<Devolucion> devoluciones;

    public enum EstadoVenta {
        PAGADO, PENDIENTE_PAGO, ANULADO
    }
}