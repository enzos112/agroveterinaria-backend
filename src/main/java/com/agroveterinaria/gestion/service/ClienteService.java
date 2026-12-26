package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.AbonoDTO;
import com.agroveterinaria.gestion.dto.response.VentaPendienteDTO;
import com.agroveterinaria.gestion.model.Cliente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface ClienteService {
    Page<Cliente> listarPaginado(Pageable pageable);
    List<Cliente> buscarPorNombreOTelefono(String termino);
    Cliente guardar(Cliente cliente);
    Cliente actualizar(Long id, Cliente cliente);
    void eliminar(Long id);
    List<VentaPendienteDTO> ventasPendientes(Long id);
    Cliente registrarAbono(Long id, AbonoDTO dto);
}