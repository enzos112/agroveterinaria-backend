package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.SalidaLote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalidaLoteRepository extends JpaRepository<SalidaLote, Long> {
    List<SalidaLote> findByDetalleIdOrderById(Long detalleId);
}
