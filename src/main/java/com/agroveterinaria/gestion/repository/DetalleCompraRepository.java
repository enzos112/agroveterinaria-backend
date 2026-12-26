package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.DetalleCompra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DetalleCompraRepository extends JpaRepository<DetalleCompra, Long> {
    Optional<DetalleCompra> findFirstByVarianteIdOrderByIdDesc(Long varianteId);
}