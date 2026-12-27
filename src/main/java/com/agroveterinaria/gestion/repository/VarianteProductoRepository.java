package com.agroveterinaria.gestion.repository;

import com.agroveterinaria.gestion.model.VarianteProducto;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface VarianteProductoRepository extends JpaRepository<VarianteProducto, Long> {

    List<VarianteProducto> findByProductoId(Long productoId);

    List<VarianteProducto> findByProductoIdInOrderById(Collection<Long> productoIds);

    @EntityGraph(attributePaths = {"producto.categoria", "producto.marca", "producto.unidadMedida", "producto.proveedor"})
    List<VarianteProducto> findAllByOrderById();
}