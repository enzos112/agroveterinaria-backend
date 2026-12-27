package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.BoletaCompra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface BoletaCompraRepository extends JpaRepository<BoletaCompra, Long> {

    interface Datos {
        String getNombre();
        LocalDateTime getFecha();
    }

    /** Sin el archivo, que puede pesar varios megas. */
    Optional<Datos> findDatosByCompraId(Long compraId);
}
