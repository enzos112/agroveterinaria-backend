package com.agroveterinaria.gestion.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Entity
@Table(name = "productos")
public class Producto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, length = 100)
    private String nombre;

    /** Cuánto trae cada uno: «500 ML». Null si no hace falta o si se vende a granel. */
    @Column(length = 20)
    private String medida;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    // --- PRECIOS Y STOCK PRINCIPAL ---

    @NotNull(message = "El precio de compra es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false)
    @Column(precision = 10, scale = 2)
    private BigDecimal precioCompra;

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false)
    @Column(precision = 10, scale = 2)
    private BigDecimal precioVenta;

    @NotNull
    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal stock = BigDecimal.ZERO; // suma de sus lotes en unidad base; solo lo cambia InventarioService

    @Version
    @JsonIgnore
    private long version;

    @Min(value = 0)
    private Integer stockMinimo = 5;

    private boolean activo = true;

    @Column(nullable = false)
    private boolean tieneVencimiento = true;

    // --- RELACIONES ---

    @ManyToOne
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne
    @JoinColumn(name = "marca_id", nullable = false)
    private Marca marca;

    @ManyToOne
    @JoinColumn(name = "unidad_medida_id", nullable = false)
    private UnidadMedida unidadMedida;

    @ManyToOne
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    @Column(unique = true)
    private String codigoBarras;

    /** Como se muestra en todas partes: sin la medida se confundirían el de 250 ML y el de 500 ML. */
    public String nombreConMedida() {
        return medida == null ? nombre : nombre + " " + medida;
    }
}