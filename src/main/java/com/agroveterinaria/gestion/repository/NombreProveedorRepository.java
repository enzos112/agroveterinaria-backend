package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.NombreProveedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NombreProveedorRepository extends JpaRepository<NombreProveedor, Long> {

    List<NombreProveedor> findByProveedorId(Long proveedorId);
}
