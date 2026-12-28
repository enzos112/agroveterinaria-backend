package com.agroveterinaria.gestion.service;

import com.agroveterinaria.gestion.model.CambioPrecio;
import com.agroveterinaria.gestion.model.CambioPrecio.Motivo;
import com.agroveterinaria.gestion.model.VarianteProducto;
import com.agroveterinaria.gestion.repository.CambioPrecioRepository;
import com.agroveterinaria.gestion.repository.VarianteProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class HistorialPrecios {

    private final CambioPrecioRepository cambioRepository;
    private final VarianteProductoRepository varianteRepository;
    private final InventarioService inventarioService;

    /** Se llama después de tocar costos o precios: solo guarda las presentaciones que de verdad cambiaron. */
    public void anotar(Collection<Long> productoIds, Motivo motivo) {
        anotar(varianteRepository.findByProductoIdInOrderById(productoIds), motivo);
    }

    /** Lo que ya existía cuando se empezó a guardar el historial. */
    public void anotarIniciales() {
        anotar(varianteRepository.findAllByOrderById(), Motivo.INICIAL);
    }

    private void anotar(List<VarianteProducto> variantes, Motivo motivo) {
        if (variantes.isEmpty()) return;
        Map<Long, BigDecimal> costos = inventarioService.preciosMinimos(variantes);
        Map<Long, CambioPrecio> ultimos = cambioRepository.ultimos(costos.keySet()).stream()
                .collect(Collectors.toMap(c -> c.getVariante().getId(), c -> c));
        LocalDateTime ahora = LocalDateTime.now();
        for (VarianteProducto v : variantes) {
            CambioPrecio ultimo = ultimos.get(v.getId());
            BigDecimal costo = costos.get(v.getId()), precio = v.getPrecioVentaPublico();
            if (ultimo != null && ultimo.getCosto().compareTo(costo) == 0 && ultimo.getPrecioVenta().compareTo(precio) == 0) continue;
            CambioPrecio cambio = new CambioPrecio();
            cambio.setVariante(v);
            cambio.setFecha(ahora);
            cambio.setCosto(costo);
            cambio.setPrecioVenta(precio);
            cambio.setMotivo(ultimo == null ? Motivo.INICIAL : motivo);
            cambioRepository.save(cambio);
        }
    }
}
