package com.agroveterinaria.gestion.repository;

import java.math.BigDecimal;
import com.agroveterinaria.gestion.model.Compra;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO;
import java.util.List;
import java.util.Optional;

import java.time.LocalDate;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    @Query("SELECT c FROM Compra c WHERE " +
            "(:proveedorId IS NULL OR c.proveedor.id = :proveedorId) AND " +
            "(:estadoPago IS NULL OR c.estadoPago = :estadoPago) AND " +
            "(cast(:fechaInicio as date) IS NULL OR c.fechaCompra >= :fechaInicio) AND " +
            "(cast(:fechaFin as date) IS NULL OR c.fechaCompra <= :fechaFin)")
    Page<Compra> buscarConFiltros(@Param("proveedorId") Long proveedorId,
                                  @Param("estadoPago") Compra.EstadoPagoCompra estadoPago,
                                  @Param("fechaInicio") LocalDate fechaInicio,
                                  @Param("fechaFin") LocalDate fechaFin,
                                  Pageable pageable);

    List<Compra> findByCostoFleteGreaterThan(BigDecimal minimo);

    @Query("SELECT c.id FROM Compra c WHERE c.orden.id = :ordenId")
    Optional<Long> idPorOrden(Long ordenId);

    @Query("SELECT new com.agroveterinaria.gestion.dto.response.DeudaProveedorDTO(c.proveedor.id, c.proveedor.nombreEmpresa, SUM(c.costoTotalProductos - c.montoPagado)) " +
            "FROM Compra c WHERE c.estadoPago IN ('DEUDA', 'PARCIAL') " +
            "GROUP BY c.proveedor.id, c.proveedor.nombreEmpresa")
    List<DeudaProveedorDTO> obtenerDeudasPorProveedor();

    @Query("SELECT COALESCE(SUM(c.costoFlete), 0) FROM Compra c WHERE c.fechaCompra BETWEEN :desde AND :hasta")
    BigDecimal sumarFletes(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("SELECT c FROM Compra c JOIN FETCH c.proveedor WHERE c.fechaCompra BETWEEN :desde AND :hasta ORDER BY c.fechaCompra, c.id")
    List<Compra> entre(LocalDate desde, LocalDate hasta);

    @Query("SELECT c FROM Compra c JOIN FETCH c.proveedor WHERE c.estadoPago <> 'PAGADO' ORDER BY c.fechaCompra, c.id")
    List<Compra> conDeuda();
}
