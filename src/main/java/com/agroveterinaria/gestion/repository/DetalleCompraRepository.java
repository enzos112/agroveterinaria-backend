package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.DetalleCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface DetalleCompraRepository extends JpaRepository<DetalleCompra, Long> {

    /** Lo que costó cada presentación en su última compra. */
    @Query("SELECT d.variante.id AS varianteId, d.costoUnitario AS costo FROM DetalleCompra d " +
            "WHERE d.id IN (SELECT MAX(u.id) FROM DetalleCompra u WHERE u.variante.id IN :varianteIds GROUP BY u.variante.id)")
    List<UltimoCosto> ultimosCostos(Collection<Long> varianteIds);

    interface UltimoCosto {
        Long getVarianteId();
        BigDecimal getCosto();
    }

    @Query("SELECT d FROM DetalleCompra d JOIN FETCH d.variante v JOIN FETCH v.producto WHERE d.compra.id = :compraId ORDER BY d.id")
    List<DetalleCompra> deCompra(Long compraId);

    /** Lo que trajo cada compra que todavía se le debe, de la más antigua a la más nueva. */
    @Query("SELECT d FROM DetalleCompra d JOIN FETCH d.compra c LEFT JOIN FETCH c.orden JOIN FETCH d.variante v JOIN FETCH v.producto " +
            "WHERE c.proveedor.id = :proveedorId AND c.estadoPago <> 'PAGADO' ORDER BY c.fechaCompra, c.id, d.id")
    List<DetalleCompra> porPagarA(Long proveedorId);

    /** Qué presentaciones nos vendió cada proveedor. */
    @Query("SELECT DISTINCT d.variante.id AS varianteId, d.compra.proveedor.id AS proveedorId FROM DetalleCompra d")
    List<Vendido> vendidoPorProveedor();

    interface Vendido {
        Long getVarianteId();
        Long getProveedorId();
    }

    @Query("SELECT d FROM DetalleCompra d JOIN FETCH d.compra c JOIN FETCH c.proveedor WHERE d.variante.id = :varianteId " +
            "AND (:proveedorId IS NULL OR c.proveedor.id = :proveedorId) AND c.fechaCompra >= :desde ORDER BY c.fechaCompra, d.id")
    List<DetalleCompra> costosDe(Long varianteId, Long proveedorId, LocalDate desde);

    @Query("SELECT d FROM DetalleCompra d WHERE d.compra.fechaCompra BETWEEN :desde AND :hasta ORDER BY d.compra.fechaCompra, d.compra.id, d.id")
    List<DetalleCompra> deComprasEntre(LocalDate desde, LocalDate hasta);
}
