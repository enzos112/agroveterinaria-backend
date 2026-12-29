package com.agroveterinaria.gestion.service.impl;

import com.agroveterinaria.gestion.dto.request.AgregarStockLoteDTO;
import com.agroveterinaria.gestion.dto.request.CorregirLoteDTO;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.agroveterinaria.gestion.repository.DetalleCompraRepository.UltimoCosto;
import com.agroveterinaria.gestion.service.InventarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class InventarioServiceImpl implements InventarioService {

    private final LoteProductoRepository loteRepository;
    private final VarianteProductoRepository varianteRepository;
    private final ProductoRepository productoRepository;
    private final AjusteStockRepository ajusteRepository;
    private final SalidaLoteRepository salidaRepository;
    private final UsuarioRepository usuarioRepository;
    private final DetalleCompraRepository detalleCompraRepository;

    @Override
    public LoteProducto ingresar(VarianteProducto variante, BigDecimal cantidad, LocalDate fechaVencimiento, LocalDate fechaIngreso) {
        if (variante.getProducto().isTieneVencimiento() && fechaVencimiento == null) {
            throw new IllegalArgumentException("Falta la fecha de vencimiento de " + nombre(variante) + ".");
        }
        LoteProducto lote = crearLote(variante, cantidad, fechaVencimiento, fechaIngreso);
        actualizarTotal(variante.getProducto());
        return lote;
    }

    @Override
    public void vender(DetalleVenta detalle) {
        descontar(detalle.getVariante(), detalle.getCantidad(), detalle.isVencido()).forEach((lote, cantidad) -> {
            SalidaLote salida = new SalidaLote();
            salida.setDetalle(detalle);
            salida.setLote(lote);
            salida.setCantidad(cantidad);
            salidaRepository.save(salida);
        });
        actualizarTotal(detalle.getVariante().getProducto());
    }

    @Override
    public void devolver(DetalleVenta detalle, BigDecimal cantidad) {
        List<SalidaLote> salidas = salidaRepository.findByDetalleIdOrderById(detalle.getId());
        BigDecimal pendiente = cantidad;
        // Primero al lote que vence antes, para que sea lo próximo en venderse
        for (SalidaLote salida : salidas) {
            BigDecimal vuelve = salida.getCantidad().min(pendiente);
            sumar(salida.getLote(), vuelve);
            salida.setCantidad(salida.getCantidad().subtract(vuelve));
            pendiente = pendiente.subtract(vuelve);
        }
        if (salidas.isEmpty()) {
            // Las primeras ventas no anotaban el lote: solo hay certeza si el producto tuvo uno
            List<LoteProducto> lotes = loteRepository.findByVarianteId(detalle.getVariante().getId());
            if (lotes.size() != 1) {
                throw new IllegalArgumentException("No se sabe de qué lote salió " + nombre(detalle.getVariante()) + ". No se hizo la devolución.");
            }
            sumar(lotes.getFirst(), cantidad);
        }
        actualizarTotal(detalle.getVariante().getProducto());
    }

    /** Lo que costó la presentación: nunca se vende por debajo. */
    @Override
    public BigDecimal precioMinimo(VarianteProducto variante) {
        return preciosMinimos(List.of(variante)).get(variante.getId());
    }

    @Override
    public Map<Long, BigDecimal> preciosMinimos(Collection<VarianteProducto> variantes) {
        Map<Long, BigDecimal> ultimos = detalleCompraRepository.ultimosCostos(variantes.stream().map(VarianteProducto::getId).toList()).stream()
                .collect(Collectors.toMap(UltimoCosto::getVarianteId, UltimoCosto::getCosto));
        return variantes.stream().collect(Collectors.toMap(VarianteProducto::getId, v -> precioMinimo(v, ultimos.get(v.getId()))));
    }

    private static BigDecimal precioMinimo(VarianteProducto variante, BigDecimal ultimoCosto) {
        BigDecimal costoBase = variante.getProducto().getPrecioCompra();
        BigDecimal factor = variante.getFactorConversion();
        // El costo base está redondeado a céntimos: si sale de la última compra, vale el costo exacto de esta.
        // Si no coincide, es que después lo editaron a mano o se compró otra presentación.
        return Optional.ofNullable(ultimoCosto)
                .filter(costo -> costo.divide(factor, 2, RoundingMode.HALF_UP).max(new BigDecimal("0.01")).compareTo(costoBase) == 0)
                .orElseGet(() -> costoBase.multiply(factor).setScale(2, RoundingMode.CEILING));
    }

    @Override
    public Producto abrirUnidad(Long varianteId) {
        VarianteProducto cerrada = buscarVariante(varianteId);
        if (!cerrada.isSePuedeAbrir() || cerrada.getFactorConversion().compareTo(BigDecimal.ONE) <= 0) {
            throw new IllegalArgumentException(nombre(cerrada) + " no se puede abrir.");
        }
        VarianteProducto suelta = varianteRepository.findByProductoId(cerrada.getProducto().getId()).stream()
                .filter(v -> v.getFactorConversion().compareTo(BigDecimal.ONE) == 0)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Falta una presentación de 1 unidad base para vender suelto."));

        // Medio saco comprado como 0.5 también se abre: pasa lo que trae
        LocalDate hoy = LocalDate.now();
        BigDecimal queda = sumar(loteRepository.conStock(varianteId).stream().filter(l -> !l.vencido(hoy)).toList());
        BigDecimal abre = queda.signum() > 0 ? queda.min(BigDecimal.ONE) : BigDecimal.ONE;
        // El primero en salir es el que vence antes
        LocalDate vence = descontar(cerrada, abre, false).keySet().iterator().next().getFechaVencimiento();
        crearLote(suelta, cerrada.getFactorConversion().multiply(abre).setScale(2, RoundingMode.HALF_UP), vence, hoy);
        actualizarTotal(cerrada.getProducto());
        return cerrada.getProducto();
    }

    @Override
    public Producto agregarLote(AgregarStockLoteDTO dto) {
        VarianteProducto variante = buscarVariante(dto.getVarianteId());
        LoteProducto lote = ingresar(variante, dto.getCantidad(), dto.getFechaVencimiento(), LocalDate.now());
        lote.setNumeroLote(dto.getNumeroLote());
        anotar(lote, dto.getCantidad(), AjusteStock.Motivo.INGRESO);
        return variante.getProducto();
    }

    @Override
    public Producto corregirLote(Long loteId, CorregirLoteDTO dto) {
        LoteProducto lote = loteRepository.findById(loteId)
                .orElseThrow(() -> new RuntimeException("Lote no encontrado"));
        if (lote.getStockActual().compareTo(dto.getCantidadVista()) != 0) {
            throw new IllegalArgumentException("El stock de este lote cambió: ahora hay "
                    + texto(lote.getStockActual()) + ". Revísalo y vuelve a intentar.");
        }
        BigDecimal diferencia = dto.getCantidadReal().subtract(lote.getStockActual());
        if (diferencia.signum() == 0) {
            throw new IllegalArgumentException("La cantidad es la misma que ya está registrada.");
        }
        if (diferencia.signum() > 0 && dto.getMotivo() != AjusteStock.Motivo.CONTEO) {
            throw new IllegalArgumentException("Una merma, pérdida o vencimiento no puede aumentar el stock.");
        }
        lote.setStockActual(dto.getCantidadReal());
        anotar(lote, diferencia, dto.getMotivo());
        Producto producto = lote.getVariante().getProducto();
        actualizarTotal(producto);
        return producto;
    }

    /** Saca de los lotes que vencen antes: solo de los vigentes o, si se pide, solo de los vencidos. Devuelve cuánto salió de cada uno, en ese orden. */
    private Map<LoteProducto, BigDecimal> descontar(VarianteProducto variante, BigDecimal cantidad, boolean vencidos) {
        LocalDate hoy = LocalDate.now();
        Map<Boolean, List<LoteProducto>> porVigencia = loteRepository.conStock(variante.getId()).stream()
                .collect(Collectors.partitioningBy(l -> l.vencido(hoy)));
        List<LoteProducto> elegidos = porVigencia.get(vencidos);
        BigDecimal disponible = sumar(elegidos);
        if (disponible.compareTo(cantidad) < 0) {
            BigDecimal vencido = vencidos ? BigDecimal.ZERO : sumar(porVigencia.get(true));
            throw new IllegalArgumentException("Stock insuficiente de " + nombre(variante) + (vencidos ? " vencido" : "") + ": quedan " + texto(disponible)
                    + (vencido.signum() > 0 ? " (más " + texto(vencido) + " vencidos, que se venden aparte)." : "."));
        }

        Map<LoteProducto, BigDecimal> salidas = new LinkedHashMap<>();
        BigDecimal pendiente = cantidad;
        for (LoteProducto lote : elegidos) {
            if (pendiente.signum() == 0) break;
            BigDecimal sale = lote.getStockActual().min(pendiente);
            lote.setStockActual(lote.getStockActual().subtract(sale));
            pendiente = pendiente.subtract(sale);
            salidas.put(lote, sale);
        }
        return salidas;
    }

    private LoteProducto crearLote(VarianteProducto variante, BigDecimal cantidad, LocalDate vence, LocalDate ingreso) {
        LoteProducto lote = new LoteProducto();
        lote.setVariante(variante);
        lote.setStockActual(cantidad);
        lote.setFechaVencimiento(vence);
        lote.setFechaIngreso(ingreso);
        return loteRepository.save(lote);
    }

    /** Se vuelve a sumar en vez de restar, para que el total nunca se aleje de los lotes. */
    @Override
    public void actualizarTotal(Producto producto) {
        producto.setStock(loteRepository.sumarEnUnidadBase(producto.getId()).setScale(3, RoundingMode.HALF_UP));
        productoRepository.save(producto);
    }

    private void anotar(LoteProducto lote, BigDecimal cantidad, AjusteStock.Motivo motivo) {
        String nombreUsuario = SecurityContextHolder.getContext().getAuthentication().getName();
        AjusteStock ajuste = new AjusteStock();
        ajuste.setLote(lote);
        ajuste.setCantidad(cantidad);
        ajuste.setMotivo(motivo);
        ajuste.setFecha(LocalDateTime.now());
        ajuste.setUsuario(usuarioRepository.findByNombreUsuario(nombreUsuario)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado")));
        ajusteRepository.save(ajuste);
    }

    private VarianteProducto buscarVariante(Long id) {
        return varianteRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Presentación no encontrada"));
    }

    private static void sumar(LoteProducto lote, BigDecimal cantidad) {
        lote.setStockActual(lote.getStockActual().add(cantidad));
    }

    private static BigDecimal sumar(List<LoteProducto> lotes) {
        return lotes.stream().map(LoteProducto::getStockActual).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String nombre(VarianteProducto variante) {
        return variante.getProducto().nombreConMedida() + " (" + variante.getNombreVariante() + ")";
    }

    private static String texto(BigDecimal cantidad) {
        return cantidad.signum() == 0 ? "0" : cantidad.stripTrailingZeros().toPlainString();
    }
}
