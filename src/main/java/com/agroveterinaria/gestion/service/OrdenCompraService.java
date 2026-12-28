package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.dto.request.ConfirmarOrdenRequest;
import com.agroveterinaria.gestion.dto.request.OrdenCompraRequest;
import com.agroveterinaria.gestion.dto.request.PagoOrdenRequest;
import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.OrdenCompra;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrdenCompraService {
    Page<OrdenCompraDTO> listar(Boolean cotizacion, OrdenCompra.Estado estado, Pageable pageable);
    OrdenCompraDTO ver(Long id);
    OrdenCompraDTO crear(OrdenCompraRequest dto);
    /** Si ya estaba confirmada vuelve a quedar pendiente: el proveedor tiene que confirmar lo nuevo. */
    OrdenCompraDTO modificar(Long id, OrdenCompraRequest dto);
    OrdenCompraDTO confirmar(Long id, ConfirmarOrdenRequest dto);
    OrdenCompraDTO anular(Long id);
    OrdenCompraDTO pagar(Long id, PagoOrdenRequest dto);
    OrdenCompraDTO anularPago(Long id);
}
