package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.LoteProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface LoteProductoRepository extends JpaRepository<LoteProducto, Long> {

    /** Con stock, primero lo que vence antes; lo que no vence va al final (MySQL lo pondría primero). */
    @Query("SELECT l FROM LoteProducto l WHERE l.variante.id = :varianteId AND l.stockActual > 0 " +
            "ORDER BY CASE WHEN l.fechaVencimiento IS NULL THEN 1 ELSE 0 END, l.fechaVencimiento, l.id")
    List<LoteProducto> conStock(Long varianteId);

    @Query("SELECT l FROM LoteProducto l WHERE l.fechaVencimiento BETWEEN :hoy AND :limite AND l.stockActual > 0")
    List<LoteProducto> findLotesPorVencer(LocalDate hoy, LocalDate limite);

    List<LoteProducto> findByVarianteId(Long varianteId);

    /** Todo lo que hay del producto, en unidad base: 2 sacos de 50 más 3 kilos sueltos son 103. */
    @Query("SELECT COALESCE(SUM(l.stockActual * COALESCE(v.factorConversion, 1)), 0) " +
            "FROM LoteProducto l JOIN l.variante v WHERE v.producto.id = :productoId")
    BigDecimal sumarEnUnidadBase(Long productoId);
}
