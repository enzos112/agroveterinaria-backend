package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.OrdenCompra;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    @Query("SELECT o FROM OrdenCompra o WHERE :estado IS NULL OR o.estado = :estado")
    Page<OrdenCompra> listar(OrdenCompra.Estado estado, Pageable pageable);
}
