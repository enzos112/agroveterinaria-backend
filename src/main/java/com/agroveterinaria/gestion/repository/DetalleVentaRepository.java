package com.agroveterinaria.gestion.repository;

import java.time.LocalDateTime;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.agroveterinaria.gestion.reporte.LineaVendida;
import com.agroveterinaria.gestion.model.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Long> {
    List<DetalleVenta> findByVentaId(Long ventaId);

    /** Lo vendido que el cliente conserva: sin ventas anuladas ni productos devueltos. */
    @Query("""
            SELECT new com.agroveterinaria.gestion.reporte.LineaVendida(v.id, v.fechaVenta,
                   CASE WHEN p.medida IS NULL THEN p.nombre ELSE CONCAT(p.nombre, ' ', p.medida) END, va.nombreVariante, s.nombre,
                   d.cantidad, d.cantidadDevuelta, d.subtotal, d.costoUnitario, p.precioCompra, va.factorConversion, p.id, c.nombre)
            FROM DetalleVenta d JOIN d.venta v LEFT JOIN d.variante va LEFT JOIN va.producto p LEFT JOIN p.categoria c LEFT JOIN d.servicio s
            WHERE v.estado <> 'ANULADO' AND d.cantidad > d.cantidadDevuelta AND v.fechaVenta >= :inicio AND v.fechaVenta < :fin
            """)
    List<LineaVendida> vendidoEntre(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    /** Cuándo se vendió por última vez cada producto. */
    @Query("SELECT p.id AS productoId, MAX(v.fechaVenta) AS fecha FROM DetalleVenta d JOIN d.venta v JOIN d.variante va JOIN va.producto p " +
            "WHERE v.estado <> 'ANULADO' AND d.cantidad > d.cantidadDevuelta GROUP BY p.id")
    List<UltimaVenta> ultimasVentas();

    interface UltimaVenta {
        Long getProductoId();
        LocalDateTime getFecha();
    }

    /** También las líneas anuladas y devueltas. */
    @Query("SELECT d FROM DetalleVenta d JOIN d.venta v WHERE v.fechaVenta >= :inicio AND v.fechaVenta < :fin ORDER BY v.fechaVenta, v.id, d.id")
    List<DetalleVenta> deVentasEntre(LocalDateTime inicio, LocalDateTime fin);
}
