package com.agroveterinaria.gestion.repository;

import org.springframework.data.jpa.repository.Query;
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

    /** Todo el catálogo en una consulta: lo que se cargue después en la misma transacción ya no lo pide fila por fila. */
    @Query("SELECT v FROM VarianteProducto v JOIN FETCH v.producto p LEFT JOIN FETCH p.categoria LEFT JOIN FETCH p.marca " +
            "LEFT JOIN FETCH p.unidadMedida LEFT JOIN FETCH p.proveedor ORDER BY p.nombre, p.medida, p.id, v.factorConversion, v.id")
    List<VarianteProducto> catalogo();
}
