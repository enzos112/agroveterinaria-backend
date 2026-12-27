package com.agroveterinaria.gestion.repository;

import java.math.BigDecimal;
import com.agroveterinaria.gestion.model.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {
    List<Cliente> findByNombreCompletoContainingIgnoreCaseOrTelefonoContaining(String nombre, String telefono);

    List<Cliente> findByDeudaActualGreaterThanOrderByDeudaActualDesc(BigDecimal monto);
}
