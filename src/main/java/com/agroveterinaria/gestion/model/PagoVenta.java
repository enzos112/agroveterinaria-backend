package com.agroveterinaria.gestion.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "pagos_venta")
public class PagoVenta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    /** Negativo si es dinero que se devolvió. */
    @NotNull
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @NotNull
    private LocalDateTime fechaPago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MetodoPago metodoPago;

    public enum MetodoPago {
        EFECTIVO, YAPE, PLIN, TRANSFERENCIA, CREDITO_DEVOLUCION;

        public void validarCobro() {
            if (this == CREDITO_DEVOLUCION) {
                throw new IllegalArgumentException("Cobra en efectivo, Yape, Plin o transferencia.");
            }
        }
    }
}