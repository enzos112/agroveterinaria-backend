package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.OrdenCompra;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    /** cotizacion: true, las que nunca se confirmaron; false, las que ya son orden de compra; null, todas. */
    @Query("SELECT o FROM OrdenCompra o WHERE (:estado IS NULL OR o.estado = :estado) AND (:cotizacion IS NULL "
            + "OR (:cotizacion = TRUE AND o.fechaConfirmacion IS NULL) OR (:cotizacion = FALSE AND o.fechaConfirmacion IS NOT NULL))")
    Page<OrdenCompra> listar(Boolean cotizacion, OrdenCompra.Estado estado, Pageable pageable);

    /** Las que se pagaron en esas fechas y todavía no llegan. Al llegar, el pago ya es de la compra. */
    @Query("SELECT o FROM OrdenCompra o JOIN FETCH o.proveedor WHERE o.montoPagado IS NOT NULL AND o.estado <> 'RECIBIDA' AND o.fechaPago >= :inicio AND o.fechaPago < :fin")
    List<OrdenCompra> pagadasSinLlegar(LocalDateTime inicio, LocalDateTime fin);
}
