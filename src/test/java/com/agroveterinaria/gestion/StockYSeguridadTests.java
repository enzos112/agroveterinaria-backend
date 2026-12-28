package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StockYSeguridadTests {

    static final String VENCE = LocalDate.now().plusYears(1).toString();
    static final String VENCIDO = LocalDate.now().minusDays(1).toString();

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired UnidadMedidaRepository unidades;
    @Autowired ProveedorRepository proveedores;
    @Autowired ArqueoCajaRepository cajas;
    @Autowired ProductoRepository productos;
    @Autowired LoteProductoRepository lotes;
    @Autowired VarianteProductoRepository variantes;
    @Autowired AjusteStockRepository ajustes;
    @Autowired SalidaLoteRepository salidas;
    @Autowired CompraRepository compras;
    @Autowired PagoProveedorRepository pagos;

    String admin, vendedor;
    long proveedorId;

    @BeforeEach
    void preparar() throws Exception {
        if (usuarios.findByNombreUsuario("vende").isEmpty()) {
            Usuario v = new Usuario();
            v.setNombreUsuario("vende");
            v.setContrasena(encoder.encode("clave"));
            v.setNombreCompleto("Vendedor");
            v.setRol(Usuario.Rol.VENDEDOR);
            usuarios.save(v);

            Proveedor p = new Proveedor();
            p.setNombreEmpresa("PROVEEDOR");
            p.setRuc("20123456789");
            p.setTelefono("912345678");
            proveedores.save(p);

            ArqueoCaja caja = new ArqueoCaja();
            caja.setFechaApertura(LocalDateTime.now());
            caja.setSaldoInicialEfectivo(new BigDecimal("100"));
            caja.setSaldoEsperadoEfectivo(new BigDecimal("100"));
            caja.setSaldoEsperadoDigital(BigDecimal.ZERO);
            caja.setEstado(ArqueoCaja.EstadoCaja.ABIERTA);
            cajas.save(caja);
        }
        proveedorId = proveedores.findAll().getFirst().getId();
        admin = entrar("admin", "clave-de-prueba");
        vendedor = entrar("vende", "clave");
    }

    // ---------- stock ----------

    @Test
    void loQueNoVenceSeCompraYSeVende() throws Exception {
        long collar = producto("UNIDAD", false);
        comprar(collar, "5", null).andExpect(status().isOk());
        vender(collar, "2").andExpect(status().isOk());
        assertStock(collar, "3");
        verificarTotal(collar, "3");
    }

    @Test
    void loQueVenceNoSeCompraSinFecha() throws Exception {
        long vacuna = producto("UNIDAD", true);
        comprar(vacuna, "5", null).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("fecha de vencimiento")));
        assertStock(vacuna, "0");
    }

    @Test
    void sacosYKilosCuadranAlComprarAbrirYVender() throws Exception {
        long kilo = producto("KILOGRAMO", true);
        long saco = presentacion(kilo, "50", true);
        assertEquals(VarianteProducto.UnidadMedida.KG, variantes.findById(kilo).orElseThrow().getUnidadMedida());

        comprar(saco, "2", VENCE).andExpect(status().isOk());
        verificarTotal(saco, "100");
        vender(kilo, "3").andExpect(status().isBadRequest()); // aún no se abre ninguno

        pedir(HttpMethod.POST, "/api/productos/abrir/" + saco, admin, null).andExpect(status().isOk());
        assertStock(saco, "1");
        assertStock(kilo, "50");
        verificarTotal(saco, "100");
        assertEquals(VENCE, lotesDe(kilo).getFirst().getFechaVencimiento().toString());

        vender(kilo, "2.5").andExpect(status().isOk());
        verificarTotal(saco, "97.5");
        vender(saco, "1", "200", "YAPE").andExpect(status().isOk());
        assertStock(saco, "0");
        assertStock(kilo, "47.5");
        verificarTotal(saco, "47.5");

        pedir(HttpMethod.POST, "/api/productos/abrir/" + saco, admin, null).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/productos/abrir/" + kilo, admin, null).andExpect(status().isBadRequest());
    }

    @Test
    void loVencidoNoSeVendeYPrimeroSaleLoQueVenceAntes() throws Exception {
        long vacuna = producto("UNIDAD", true);
        String pronto = LocalDate.now().toString(); // vence hoy: todavía se puede vender
        comprar(vacuna, "5", VENCE).andExpect(status().isOk());
        comprar(vacuna, "4", VENCIDO).andExpect(status().isBadRequest());
        comprar(vacuna, "4", pronto).andExpect(status().isOk());
        vencer(vacuna, pronto);
        comprar(vacuna, "1", pronto).andExpect(status().isOk());

        vender(vacuna, "7").andExpect(status().isBadRequest()).andExpect(content().string(containsString("4 vencidos")));
        vender(vacuna, "2").andExpect(status().isOk());

        List<LoteProducto> l = lotesDe(vacuna);
        assertEquals(List.of("4.00", "4.00", "0.00"), l.stream().map(x -> x.getStockActual().toString()).toList());
        String nombre = variantes.findById(vacuna).orElseThrow().getProducto().getNombre();
        pedir(HttpMethod.GET, "/api/productos/buscar?termino=" + nombre, vendedor, null)
                .andExpect(jsonPath("$[0].stock").value(4.0))
                .andExpect(jsonPath("$[0].presentaciones[0].stockActual").value(4.0))
                .andExpect(jsonPath("$[0].presentaciones[0].stockVencido").value(4.0))
                .andExpect(jsonPath("$[0].presentaciones[0].fechaVencimientoMasProxima").value(VENCIDO))
                .andExpect(jsonPath("$[0].presentaciones[0].lotes", hasSize(2)));
    }

    @Test
    void elTicketDiceSacoAunqueSeaLaUnidadDelProducto() throws Exception {
        long saco = producto("SACO", false);
        comprar(saco, "2", null).andExpect(status().isOk());
        pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":10,"descuentoGlobal":0,"detalles":[%s],"pagos":[{"monto":10,"metodoPago":"EFECTIVO"}]}
                """.formatted(item(saco, "1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].unidad").value("UNIDAD")).andExpect(jsonPath("$.productos[0].descripcion").value(containsString("(SACO)")));
    }

    @Test
    void loVencidoSeVendeAparteYPuedeBajarDelCosto() throws Exception {
        long vacuna = producto("UNIDAD", true); // cuesta 5
        String hoy = LocalDate.now().toString();
        comprar(vacuna, "4", hoy).andExpect(status().isOk());
        vencer(vacuna, hoy);
        comprar(vacuna, "5", VENCE).andExpect(status().isOk());
        String venta = """
                {"montoTotal":%s,"descuentoGlobal":0,"detalles":[{"varianteId":%d,"vencido":%s,"tipoItem":"PRODUCTO","cantidad":%s,"precioUnitarioPactado":%s,"tipoPrecio":"NEGOCIADO"}],"pagos":[{"monto":%s,"metodoPago":"YAPE"}]}
                """;
        // Rebajar bajo el costo es solo para lo vencido
        pedir(HttpMethod.POST, "/api/ventas", vendedor, venta.formatted("6", vacuna, false, "3", "2", "6")).andExpect(status().isBadRequest());
        // No completa con lo vigente
        pedir(HttpMethod.POST, "/api/ventas", vendedor, venta.formatted("10", vacuna, true, "5", "2", "10")).andExpect(status().isBadRequest());
        long id = idVenta(pedir(HttpMethod.POST, "/api/ventas", vendedor, venta.formatted("6", vacuna, true, "3", "2", "6")).andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].nombreItem").value(containsString("vencido"))).andExpect(jsonPath("$.productos[0].descripcion").value(not(containsString("(")))));
        assertEquals(List.of("1.00", "5.00"), stocks(vacuna));

        anular(id, admin).andExpect(status().isOk());
        assertEquals(List.of("4.00", "5.00"), stocks(vacuna));
    }

    @Test
    void medioSacoCompradoTambienSeAbre() throws Exception {
        long kilo = producto("KG", false), saco = presentacion(kilo, "50", true);
        ingresar(saco, "1.5", null).andExpect(status().isOk());
        for (int i = 0; i < 2; i++) pedir(HttpMethod.POST, "/api/productos/abrir/" + saco, admin, null).andExpect(status().isOk());
        assertEquals(new BigDecimal("75.00"), lotesDe(kilo).stream().map(LoteProducto::getStockActual).reduce(BigDecimal.ZERO, BigDecimal::add));
        pedir(HttpMethod.POST, "/api/productos/abrir/" + saco, admin, null).andExpect(status().isBadRequest());
    }

    @Test
    void laVentaGuardaLoRebajadoYLoBajaAlDevolver() throws Exception {
        long a = producto("UNIDAD", false), b = producto("UNIDAD", false); // precio normal 10
        ingresar(a, "9", null).andExpect(status().isOk());
        ingresar(b, "9", null).andExpect(status().isOk());
        String linea = "{\"varianteId\":%d,\"tipoItem\":\"PRODUCTO\",\"cantidad\":%s,\"precioUnitarioPactado\":%s,\"tipoPrecio\":\"NEGOCIADO\"}";
        String json = pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":58.4,"descuentoGlobal":0,"detalles":[%s,%s,%s],"pagos":[{"monto":58.4,"metodoPago":"YAPE"}]}
                """.formatted(linea.formatted(a, "2", "9.7"), linea.formatted(b, "3", "9"), linea.formatted(a, "1", "12"))) // más caro no resta
                .andExpect(status().isOk()).andExpect(jsonPath("$.descuentoAplicado").value(3.6))
                .andExpect(jsonPath("$.productos[1].precioLista").value(10.0)).andExpect(jsonPath("$.productos[1].descuento").value(3.0))
                .andReturn().getResponse().getContentAsString();
        long venta = ((Number) JsonPath.read(json, "$.id")).longValue(), detalle = ((Number) JsonPath.read(json, "$.productos[1].id")).longValue();
        BigDecimal antes = descontadoHoy();
        devolver(venta, detalle, "1", "0", admin).andExpect(status().isOk()).andExpect(jsonPath("$.descuentoAplicado").value(2.6));
        assertEquals(0, antes.subtract(descontadoHoy()).compareTo(BigDecimal.ONE));
        anular(venta, admin).andExpect(status().isOk()); // lo anulado no cuenta
        assertEquals(0, antes.subtract(descontadoHoy()).compareTo(new BigDecimal("3.6")));
    }

    @Test
    void unaVentaQueFallaNoDescuentaNada() throws Exception {
        long a = producto("UNIDAD", false), b = producto("UNIDAD", false);
        comprar(a, "5", null).andExpect(status().isOk());
        pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":20,"descuentoGlobal":0,"detalles":[%s,%s],"pagos":[{"monto":20,"metodoPago":"YAPE"}]}
                """.formatted(item(a, "1"), item(b, "1"))).andExpect(status().isBadRequest());
        assertStock(a, "5");
    }

    @Test
    void inventarioInicialYCorreccionDeLotes() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "10", null).andExpect(status().isOk());
        assertStock(collar, "10");
        long lote = lotesDe(collar).getFirst().getId();

        corregir(lote, "7", "10", "MERMA").andExpect(status().isOk());
        assertStock(collar, "7");
        verificarTotal(collar, "7");
        corregir(lote, "9", "10", "CONTEO").andExpect(status().isBadRequest()); // la pantalla estaba vieja
        corregir(lote, "9", "7", "PERDIDA").andExpect(status().isBadRequest()); // una pérdida no suma
        corregir(lote, "-1", "7", "CONTEO").andExpect(status().isBadRequest());
        assertStock(collar, "7");

        List<AjusteStock> historia = ajustes.findAll().stream().filter(x -> x.getLote().getId().equals(lote)).toList();
        assertEquals(List.of("10.00", "-3.00"), historia.stream().map(x -> x.getCantidad().toString()).toList());

        ingresar(producto("UNIDAD", true), "1", null).andExpect(status().isBadRequest());
    }

    @Test
    void dosVentasALaVezNoSePisanElStock() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "5", null).andExpect(status().isOk());
        LoteProducto unaCopia = lotesDe(collar).getFirst(), otraCopia = lotesDe(collar).getFirst();
        unaCopia.setStockActual(new BigDecimal("4"));
        lotes.saveAndFlush(unaCopia);
        otraCopia.setStockActual(new BigDecimal("3"));
        assertThrows(ObjectOptimisticLockingFailureException.class, () -> lotes.saveAndFlush(otraCopia));
    }

    @Test
    void unaCompraConCantidadNegativaSeRechaza() throws Exception {
        comprar(producto("UNIDAD", false), "-5", null).andExpect(status().isBadRequest());
    }

    // ---------- presentaciones ----------

    @Test
    void unSacoQueTambienSeVendePorKiloSeCreaCompleto() throws Exception {
        long kilo = producto("KILOGRAMO", false);
        Producto modelo = variantes.findById(kilo).orElseThrow().getProducto();
        String datos = """
                {"nombre":"%s","tieneVencimiento":false,"categoriaId":%d,"marcaId":%d,"unidadMedidaId":%d,"precioCompra":2.40,"precioVenta":%s,"margen":30,
                 "envase":{"nombre":"saco","margen":4.5,"contenido":%s,"precioVenta":%s}}""";
        Object[] ids = {unico(), modelo.getCategoria().getId(), modelo.getMarca().getId(), modelo.getUnidadMedida().getId()};
        pedir(HttpMethod.POST, "/api/productos", admin, datos.formatted(ids[0], ids[1], ids[2], ids[3], "2.39", "50", "125")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/productos", admin, datos.formatted(ids[0], ids[1], ids[2], ids[3], "3.20", "50", "119")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/productos", admin, datos.formatted(ids[0], ids[1], ids[2], ids[3], "3.20", "1", "125")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/productos", admin, datos.formatted(ids[0], ids[1], ids[2], ids[3], "3.20", "50", "125")).andExpect(status().isOk())
                .andExpect(jsonPath("$.presentaciones", hasSize(2)))
                .andExpect(jsonPath("$.presentaciones[0].margen").value(30)).andExpect(jsonPath("$.presentaciones[1].margen").value(4.5))
                .andExpect(jsonPath("$.presentaciones[1].nombre").value("SACO")).andExpect(jsonPath("$.presentaciones[1].sePuedeAbrir").value(true))
                .andExpect(jsonPath("$.presentaciones[1].factorConversion").value(50)).andExpect(jsonPath("$.presentaciones[1].precioMinimo").value(120.0));
        assertTrue(productos.findAll().stream().filter(p -> p.getNombre().equals(ids[0])).count() == 1);
    }

    @Test
    void elErrorDeEngordeCuyYaNoSePuedeRepetir() throws Exception {
        long saco = producto("SACO", false); // cuesta 5
        long id = variantes.findById(saco).orElseThrow().getProducto().getId();
        pedir(HttpMethod.POST, "/api/productos/variantes", admin, """
                {"productoId":%d,"nombreVariante":"50 KG","precioVentaPublico":3.20,"factorConversion":50,"stockMinimoAlerta":1}""".formatted(id))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("trae 50 SACO de S/ 5.00")));
        assertEquals(1, variantes.findByProductoId(id).size());
    }

    @Test
    void unProductoEnteroPuedePasarAVenderseSuelto() throws Exception {
        long saco = producto("SACO", false); // cuesta 5, se vende a 10
        comprar(saco, "4", null).andExpect(status().isOk());
        long id = variantes.findById(saco).orElseThrow().getProducto().getId();
        producto("KILOGRAMO", false);
        long kilos = unidades.findAll().stream().filter(u -> u.getNombre().equals("KILOGRAMO")).findFirst().orElseThrow().getId();
        String datos = "{\"unidadMedidaId\":%d,\"contenido\":50,\"precioVenta\":%s}";
        pedir(HttpMethod.POST, "/api/productos/" + id + "/suelto", vendedor, datos.formatted(kilos, "0.20")).andExpect(status().isForbidden());
        pedir(HttpMethod.POST, "/api/productos/" + id + "/suelto", admin, datos.formatted(kilos, "0.20")).andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(200.0)).andExpect(jsonPath("$.precioCompra").value(0.1))
                .andExpect(jsonPath("$.unidadMedida").value("KILOGRAMO"));
        pedir(HttpMethod.POST, "/api/productos/" + id + "/suelto", admin, datos.formatted(kilos, "0.20")).andExpect(status().isBadRequest());

        pedir(HttpMethod.POST, "/api/productos/abrir/" + saco, admin, null).andExpect(status().isOk());
        assertStock(saco, "3");
        verificarTotal(saco, "200");

        // Corregir cuánto trae vuelve a contar el stock: 3 × 40 más los 50 ya abiertos
        pedir(HttpMethod.PUT, "/api/productos/variantes/" + saco, admin, """
                {"productoId":%d,"nombreVariante":"SACO","precioVentaPublico":11,"factorConversion":40,"sePuedeAbrir":true,"stockMinimoAlerta":1}""".formatted(id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.presentaciones[0].precioVenta").value(11));
        verificarTotal(saco, "170");
    }

    // ---------- precio y fiado ----------

    @Test
    void nuncaSeVendeBajoElCosto() throws Exception {
        long kilo = producto("KILOGRAMO", false); // cuesta 5
        long saco = presentacion(kilo, "30", true);
        ingresar(kilo, "10", null).andExpect(status().isOk());
        vender(kilo, "1", "4.99", "YAPE").andExpect(status().isBadRequest()).andExpect(content().string(containsString("S/ 5.00")));
        vender(kilo, "1", "5", "YAPE").andExpect(status().isOk());

        comprar(saco, "2", null).andExpect(status().isOk()); // 100 entre 30 kilos: 3.33 por kilo
        vender(saco, "1", "99.99", "YAPE").andExpect(status().isBadRequest());
        vender(saco, "1", "100", "YAPE").andExpect(status().isOk());

        // Tampoco con un total menor ni con descuento
        String cuerpo = "{\"montoTotal\":%s,\"descuentoGlobal\":%s,\"detalles\":[" + item(kilo, "1") + "],\"pagos\":[{\"monto\":%s,\"metodoPago\":\"YAPE\"}]}";
        pedir(HttpMethod.POST, "/api/ventas", vendedor, cuerpo.formatted("1", "0", "1")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/ventas", vendedor, cuerpo.formatted("1", "9", "1")).andExpect(status().isBadRequest());
    }

    @Test
    void fiarRespetaElLimiteYLosAbonosPaganLoMasAntiguo() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "20", null).andExpect(status().isOk());
        long cliente = cliente("50");
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo(), digital = caja().getSaldoEsperadoDigital();

        fiar(null, collar, 1).andExpect(status().isBadRequest());
        fiar(cliente, collar, 2).andExpect(status().isOk());
        fiar(cliente, collar, 3).andExpect(status().isOk());
        fiar(cliente, collar, 1).andExpect(status().isBadRequest());
        assertStock(collar, "15");
        assertEquals(0, efectivo.compareTo(caja().getSaldoEsperadoEfectivo())); // fiar no mete dinero en caja

        abonar(cliente, "50.01", "EFECTIVO").andExpect(status().isBadRequest());
        abonar(cliente, "0", "EFECTIVO").andExpect(status().isBadRequest());
        abonar(cliente, "25", "EFECTIVO").andExpect(status().isOk()).andExpect(jsonPath("$.deudaActual").value(25.0));
        pedir(HttpMethod.GET, "/api/clientes/" + cliente + "/ventas-pendientes", vendedor, null)
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].total").value(30.0))
                // La deuda dice de qué compra es y cuánto se pagó de ella
                .andExpect(jsonPath("$[0].productos[0].cantidad").value(3.0))
                .andExpect(jsonPath("$[0].pagos", hasSize(1))).andExpect(jsonPath("$[0].pagos[0].monto").value(5.0));
        abonar(cliente, "25", "YAPE").andExpect(status().isOk()).andExpect(jsonPath("$.deudaActual").value(0.0));
        pedir(HttpMethod.GET, "/api/clientes/" + cliente + "/ventas-pendientes", vendedor, null).andExpect(jsonPath("$", hasSize(0)));

        assertEquals(0, efectivo.add(new BigDecimal("25")).compareTo(caja().getSaldoEsperadoEfectivo()));
        assertEquals(0, digital.add(new BigDecimal("25")).compareTo(caja().getSaldoEsperadoDigital()));
    }

    @Test
    void soloElAdministradorDecideElLimiteDeCredito() throws Exception {
        long cliente = cliente("50");
        String ruta = "/api/clientes/" + cliente, datos = "{\"nombreCompleto\":\"Rosa Flores\",\"limiteCredito\":%s}";
        pedir(HttpMethod.PUT, ruta, vendedor, datos.formatted("500")).andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, ruta, vendedor, datos.formatted("50")).andExpect(status().isOk());
        pedir(HttpMethod.PUT, ruta, admin, datos.formatted("60")).andExpect(jsonPath("$.limiteCredito").value(60));
        pedir(HttpMethod.POST, "/api/clientes", vendedor, datos.formatted("10")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/clientes", vendedor, datos.formatted("0")).andExpect(status().isOk());
    }

    // ---------- anulación ----------

    @Test
    void anularDevuelveElStockASusLotesYElDineroALaCaja() throws Exception {
        long vacuna = producto("UNIDAD", true);
        comprar(vacuna, "2", LocalDate.now().toString()).andExpect(status().isOk());
        comprar(vacuna, "5", VENCE).andExpect(status().isOk());
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo();
        BigDecimal vendidoHoy = vendidoHoy();

        long venta = idVenta(vender(vacuna, "3"));
        assertEquals(List.of("0.00", "4.00"), stocks(vacuna));
        anular(venta, vendedor).andExpect(status().isForbidden());
        pedir(HttpMethod.POST, "/api/ventas/" + venta + "/anular", admin, "{\"motivo\":\" \"}").andExpect(status().isBadRequest());

        anular(venta, admin).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.motivoAnulacion").value("Error"));
        assertEquals(List.of("2.00", "5.00"), stocks(vacuna));
        verificarTotal(vacuna, "7");
        assertEquals(0, efectivo.compareTo(caja().getSaldoEsperadoEfectivo()));
        assertEquals(0, vendidoHoy.compareTo(vendidoHoy()));

        anular(venta, admin).andExpect(status().isBadRequest());
        assertEquals(List.of("2.00", "5.00"), stocks(vacuna));
    }

    @Test
    void anularUnaFiadaConAbonoBorraLaDeudaYDevuelveElAbono() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "10", null).andExpect(status().isOk());
        long cliente = cliente("100");
        long venta = idVenta(fiar(cliente, collar, 4));
        fiar(cliente, collar, 1).andExpect(status().isOk());
        BigDecimal digital = caja().getSaldoEsperadoDigital();
        abonar(cliente, "15", "YAPE").andExpect(status().isOk());

        anular(venta, admin).andExpect(status().isOk());
        assertStock(collar, "9");
        assertEquals(0, digital.compareTo(caja().getSaldoEsperadoDigital()));
        // Queda solo la otra venta
        abonar(cliente, "10", "YAPE").andExpect(status().isOk()).andExpect(jsonPath("$.deudaActual").value(0.0));
    }

    @Test
    void devolverUnSoloProductoBajaElTotalYDevuelveSuDinero() throws Exception {
        long vacuna = producto("UNIDAD", true), collar = producto("UNIDAD", false);
        comprar(vacuna, "2", LocalDate.now().toString()).andExpect(status().isOk());
        comprar(vacuna, "5", VENCE).andExpect(status().isOk());
        ingresar(collar, "5", null).andExpect(status().isOk());
        BigDecimal digital = caja().getSaldoEsperadoDigital(), vendidoHoy = vendidoHoy();

        String json = pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":40,"detalles":[%s,%s],"pagos":[{"monto":40,"metodoPago":"YAPE"}]}
                """.formatted(item(vacuna, "3"), item(collar, "1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.productos", hasSize(2))).andReturn().getResponse().getContentAsString();
        long venta = ((Number) JsonPath.read(json, "$.id")).longValue();
        long linea = ((Number) JsonPath.read(json, "$.productos[0].id")).longValue();
        long lineaCollar = ((Number) JsonPath.read(json, "$.productos[1].id")).longValue();
        assertEquals(List.of("0.00", "4.00"), stocks(vacuna));

        devolver(venta, linea, "1", "0", vendedor).andExpect(status().isForbidden());
        devolver(venta, linea, "4", "0", admin).andExpect(status().isBadRequest());
        devolver(venta, linea, "0", "0", admin).andExpect(status().isBadRequest());
        devolver(venta, linea, "1", "0", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO")).andExpect(jsonPath("$.total").value(30.0))
                .andExpect(jsonPath("$.productos[0].cantidadDevuelta").value(1.0)).andExpect(jsonPath("$.productos[0].subtotal").value(20.0))
                .andExpect(jsonPath("$.pagos[1].monto").value(-10.0)).andExpect(jsonPath("$.devoluciones", hasSize(1)));
        devolver(venta, linea, "1", "0", admin).andExpect(status().isBadRequest()); // el mismo envío repetido
        assertEquals(List.of("1.00", "4.00"), stocks(vacuna));
        assertEquals(0, digital.add(new BigDecimal("30")).compareTo(caja().getSaldoEsperadoDigital()));
        assertEquals(0, vendidoHoy.add(new BigDecimal("30")).compareTo(vendidoHoy()));

        // Al devolver lo último, la venta queda anulada
        devolver(venta, linea, "2", "1", admin).andExpect(jsonPath("$.estado").value("PAGADO"));
        devolver(venta, lineaCollar, "1", "0", admin).andExpect(jsonPath("$.estado").value("ANULADO"));
        assertEquals(List.of("2.00", "5.00"), stocks(vacuna));
        assertStock(collar, "5");
        assertEquals(0, digital.compareTo(caja().getSaldoEsperadoDigital()));
        assertEquals(0, vendidoHoy.compareTo(vendidoHoy()));
    }

    @Test
    void devolverDeUnaFiadaBajaPrimeroLaDeuda() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "5", null).andExpect(status().isOk());
        long cliente = cliente("100");
        String json = fiar(cliente, collar, 4).andReturn().getResponse().getContentAsString();
        long venta = ((Number) JsonPath.read(json, "$.id")).longValue(), linea = ((Number) JsonPath.read(json, "$.productos[0].id")).longValue();
        BigDecimal digital = caja().getSaldoEsperadoDigital();
        abonar(cliente, "25", "YAPE").andExpect(status().isOk()); // debe 15

        devolver(venta, linea, "1", "0", admin).andExpect(jsonPath("$.estado").value("PENDIENTE_PAGO")).andExpect(jsonPath("$.pagos", hasSize(1)));
        abonar(cliente, "5.01", "YAPE").andExpect(status().isBadRequest()); // ahora debe 5
        devolver(venta, linea, "1", "1", admin).andExpect(jsonPath("$.estado").value("PAGADO")).andExpect(jsonPath("$.pagos[1].monto").value(-5.0));
        assertEquals(0, digital.add(new BigDecimal("20")).compareTo(caja().getSaldoEsperadoDigital()));

        anular(venta, admin).andExpect(status().isOk());
        assertStock(collar, "5");
        assertEquals(0, digital.compareTo(caja().getSaldoEsperadoDigital()));
    }

    @Test
    void unaVentaSinLoteAnotadoSoloSeAnulaSiNoHayDuda() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "5", null).andExpect(status().isOk());
        long una = idVenta(vender(collar, "2")), otra = idVenta(vender(collar, "1"));
        salidas.deleteAll();
        anular(una, admin).andExpect(status().isOk());
        assertStock(collar, "4");
        ingresar(collar, "5", null).andExpect(status().isOk());
        anular(otra, admin).andExpect(status().isBadRequest());
        assertStock(collar, "9");
    }

    @Test
    void elHistorialMuestraCadaVenta() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "5", null).andExpect(status().isOk());
        int venta = (int) idVenta(vender(collar, "2"));
        pedir(HttpMethod.GET, "/api/ventas?fecha=" + LocalDate.now(), vendedor, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(venta))
                .andExpect(jsonPath("$.content[0].nombreVendedor").value("Vendedor"))
                .andExpect(jsonPath("$.content[0].productos[0].cantidad").value(2.0))
                .andExpect(jsonPath("$.content[0].pagos[0].metodoPago").value("EFECTIVO"));
        pedir(HttpMethod.GET, "/api/ventas?fecha=2020-01-01", vendedor, null).andExpect(jsonPath("$.totalElements").value(0));
    }

    // ---------- seguridad ----------

    @Test
    void soloElAdministradorRegistraUsuarios() throws Exception {
        String datos = "{\"nombreUsuario\":\"%s\",\"contrasena\":\"%s\",\"nombreCompleto\":\"Nuevo\",\"rol\":\"VENDEDOR\"}";
        String usuario = unico(), nuevo = datos.formatted(usuario, "clave-123");
        pedir(HttpMethod.POST, "/api/usuarios", null, nuevo).andExpect(status().isUnauthorized());
        pedir(HttpMethod.POST, "/api/usuarios", vendedor, nuevo).andExpect(status().isForbidden());
        pedir(HttpMethod.GET, "/api/usuarios", vendedor, null).andExpect(status().isForbidden());
        pedir(HttpMethod.POST, "/api/usuarios", admin, datos.formatted(usuario, "corta")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, "/api/usuarios", admin, nuevo).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("contrasena"))));
        pedir(HttpMethod.POST, "/api/usuarios", admin, nuevo).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Ya existe")));
        entrar(usuario, "clave-123");
    }

    @Test
    void desactivarCortaLaSesionYNadieSeDesactivaSolo() throws Exception {
        String usuario = unico();
        String json = pedir(HttpMethod.POST, "/api/usuarios", admin, "{\"nombreUsuario\":\"%s\",\"contrasena\":\"clave-123\",\"nombreCompleto\":\"Ana\",\"rol\":\"VENDEDOR\"}".formatted(usuario))
                .andReturn().getResponse().getContentAsString();
        String ruta = "/api/usuarios/" + JsonPath.read(json, "$.id"), datos = "{\"nombreCompleto\":\"Ana\",\"rol\":\"%s\",\"activo\":%s}";
        String sesion = entrar(usuario, "clave-123");
        pedir(HttpMethod.GET, "/api/productos", sesion, null).andExpect(status().isOk());

        pedir(HttpMethod.PUT, ruta, admin, datos.formatted("VENDEDOR", false)).andExpect(status().isOk());
        pedir(HttpMethod.GET, "/api/productos", sesion, null).andExpect(status().isUnauthorized());
        pedir(HttpMethod.POST, "/api/auth/login", null, "{\"nombreUsuario\":\"%s\",\"contrasena\":\"clave-123\"}".formatted(usuario))
                .andExpect(status().isUnauthorized()).andExpect(content().string(containsString("desactivado")));

        long yo = usuarios.findByNombreUsuario("admin").orElseThrow().getId();
        pedir(HttpMethod.PUT, "/api/usuarios/" + yo, admin, datos.formatted("ADMIN", false)).andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, "/api/usuarios/" + yo, admin, datos.formatted("VENDEDOR", true)).andExpect(status().isBadRequest());
    }

    @Test
    void cambiarContrasena() throws Exception {
        String usuario = unico();
        String json = pedir(HttpMethod.POST, "/api/usuarios", admin, "{\"nombreUsuario\":\"%s\",\"contrasena\":\"clave-123\",\"nombreCompleto\":\"Ana\",\"rol\":\"VENDEDOR\"}".formatted(usuario))
                .andReturn().getResponse().getContentAsString();
        String ruta = "/api/usuarios/" + JsonPath.read(json, "$.id") + "/contrasena", sesion = entrar(usuario, "clave-123");
        pedir(HttpMethod.PUT, "/api/usuarios/mi-contrasena", sesion, "{\"actual\":\"otra-cosa\",\"nueva\":\"nueva-123\"}").andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, "/api/usuarios/mi-contrasena", null, "{\"actual\":\"clave-123\",\"nueva\":\"nueva-123\"}").andExpect(status().isUnauthorized());
        pedir(HttpMethod.PUT, "/api/usuarios/mi-contrasena", sesion, "{\"actual\":\"clave-123\",\"nueva\":\"nueva-123\"}").andExpect(status().isNoContent());
        entrar(usuario, "nueva-123");
        pedir(HttpMethod.POST, "/api/auth/login", null, "{\"nombreUsuario\":\"%s\",\"contrasena\":\"clave-123\"}".formatted(usuario)).andExpect(status().isUnauthorized());

        pedir(HttpMethod.PUT, ruta, sesion, "{\"nueva\":\"robada-123\"}").andExpect(status().isForbidden());
        pedir(HttpMethod.PUT, ruta, admin, "{\"nueva\":\"puesta-123\"}").andExpect(status().isNoContent());
        entrar(usuario, "puesta-123");
    }

    @Test
    void laClavePublicadaYaNoSirve() throws Exception {
        String falso = Jwts.builder().setSubject("admin").setExpiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor("MI_CLAVE_SUPER_SECRETA_PARA_LA_AGROVETERINARIA_RURAL_2026".getBytes(StandardCharsets.UTF_8)))
                .compact();
        pedir(HttpMethod.GET, "/api/productos", falso, null).andExpect(status().isUnauthorized());
        // Un navegador con la sesión vieja tiene que poder volver a entrar
        pedir(HttpMethod.POST, "/api/auth/login", falso, "{\"nombreUsuario\":\"admin\",\"contrasena\":\"clave-de-prueba\"}")
                .andExpect(status().isOk());
    }

    @Test
    void losGastosNoMuestranLaContrasena() throws Exception {
        pedir(HttpMethod.POST, "/api/gastos", vendedor, "{\"descripcion\":\"Pasaje\",\"monto\":5,\"categoria\":\"TRANSPORTE\"}")
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("$2a$"))));
        pedir(HttpMethod.GET, "/api/gastos", vendedor, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].descripcion").value("Pasaje"))
                .andExpect(content().string(not(containsString("contrasena"))));
    }

    @Test
    void elVendedorVendePeroNoAdministra() throws Exception {
        long collar = producto("UNIDAD", false);
        ingresar(collar, "5", null).andExpect(status().isOk());
        long lote = lotesDe(collar).getFirst().getId();
        long productoId = variantes.findById(collar).orElseThrow().getProducto().getId();

        pedir(HttpMethod.PUT, "/api/productos/" + productoId, vendedor, "{}").andExpect(status().isForbidden());
        pedir(HttpMethod.DELETE, "/api/productos/" + productoId, vendedor, null).andExpect(status().isForbidden());
        pedir(HttpMethod.POST, "/api/productos/variantes", vendedor, "{}").andExpect(status().isForbidden());
        pedir(HttpMethod.PUT, "/api/productos/lotes/" + lote, vendedor, "{}").andExpect(status().isForbidden());
        pedir(HttpMethod.POST, "/api/compras", vendedor, "{}").andExpect(status().isForbidden());
        pedir(HttpMethod.GET, "/api/compras", vendedor, null).andExpect(status().isForbidden());
        pedir(HttpMethod.GET, "/api/variantes/buscar", vendedor, null).andExpect(status().isForbidden());

        pedir(HttpMethod.GET, "/api/productos", vendedor, null).andExpect(status().isOk());
        vender(collar, "1").andExpect(status().isOk());
    }

    // ---------- ayudas ----------

    String unico() {
        return "P" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    ResultActions pedir(HttpMethod metodo, String ruta, String token, String cuerpo) throws Exception {
        var pedido = request(metodo, ruta).contentType(MediaType.APPLICATION_JSON);
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        if (cuerpo != null) pedido.content(cuerpo);
        return mvc.perform(pedido);
    }

    String entrar(String usuario, String clave) throws Exception {
        return JsonPath.read(pedir(HttpMethod.POST, "/api/auth/login", null,
                "{\"nombreUsuario\":\"%s\",\"contrasena\":\"%s\"}".formatted(usuario, clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    /** Crea un producto y devuelve el id de su presentación base. */
    long producto(String nombreUnidad, boolean vence) throws Exception {
        Categoria c = new Categoria();
        c.setNombre(unico());
        Marca m = new Marca();
        m.setNombre(unico());
        UnidadMedida u = unidades.findAll().stream().filter(x -> x.getNombre().equals(nombreUnidad)).findFirst().orElseGet(() -> {
            UnidadMedida nueva = new UnidadMedida();
            nueva.setNombre(nombreUnidad);
            nueva.setAbreviatura(nombreUnidad.substring(0, 2));
            return unidades.save(nueva);
        });
        String json = pedir(HttpMethod.POST, "/api/productos", admin, """
                {"nombre":"%s","tieneVencimiento":%s,"categoriaId":%d,"marcaId":%d,"unidadMedidaId":%d,"precioCompra":5,"precioVenta":10}
                """.formatted(unico(), vence, categorias.save(c).getId(), marcas.save(m).getId(), u.getId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.presentaciones[0].id")).longValue();
    }

    long presentacion(long base, String factor, boolean seAbre) throws Exception {
        long productoId = variantes.findById(base).orElseThrow().getProducto().getId();
        String json = pedir(HttpMethod.POST, "/api/productos/variantes", admin, """
                {"productoId":%d,"nombreVariante":"SACO","precioVentaPublico":400,"factorConversion":%s,"sePuedeAbrir":%s,"stockMinimoAlerta":1}
                """.formatted(productoId, factor, seAbre))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.presentaciones[1].id")).longValue();
    }

    // ---------- reportes ----------

    @Test
    void elReporteRestaCostosGastosYFletesPeroNoLoAnulado() throws Exception {
        String antes = reporte();
        long variante = producto("UNIDAD", false); // cuesta 5
        comprar(variante, "10", null).andExpect(status().isOk());
        Compra compra = compras.findAll().getLast();
        compra.setCostoFlete(new BigDecimal("3"));
        compras.save(compra);
        long anulada = idVenta(vender(variante, "1"));
        anular(anulada, admin).andExpect(status().isOk());
        vender(variante, "4").andExpect(status().isOk());
        pedir(HttpMethod.POST, "/api/gastos", vendedor, "{\"descripcion\":\"Luz\",\"monto\":2.5,\"categoria\":\"OTROS\"}").andExpect(status().isOk());

        // El costo queda fijo aunque después suba
        Producto producto = variantes.findById(variante).orElseThrow().getProducto();
        producto.setPrecioCompra(new BigDecimal("9"));
        productos.save(producto);

        String despues = reporte();
        assertSubio(antes, despues, "cantidadVentas", "1");
        assertSubio(antes, despues, "ventas", "40");
        assertSubio(antes, despues, "costo", "20");
        assertSubio(antes, despues, "gastos", "2.5");
        assertSubio(antes, despues, "fletes", "3");
        assertSubio(antes, despues, "gananciaNeta", "14.5");
        List<Number> ganancia = JsonPath.read(despues, "$.productos[?(@.nombre == '" + producto.getNombre() + " (UNIDAD)')].ganancia");
        assertEquals(20.0, ganancia.getFirst().doubleValue());

        // Lo que menos se vende sale del inventario: aparece aunque no se haya vendido nada
        Producto quieto = variantes.findById(producto("UNIDAD", false)).orElseThrow().getProducto();
        long suya = variantes.findByProductoId(quieto.getId()).getFirst().getId();
        comprar(suya, "3", null).andExpect(status().isOk());
        String conQuieto = reporte();
        String fila = "$.menosVendidos[?(@.nombre =~ /^%s( - .*)?$/)]";
        assertEquals(List.of(0.0), JsonPath.<List<Number>>read(conQuieto, fila.formatted(quieto.getNombre()) + ".ventas").stream().map(Number::doubleValue).toList());
        assertEquals(List.of(6.0), JsonPath.<List<Number>>read(conQuieto, fila.formatted(producto.getNombre()) + ".stock").stream().map(Number::doubleValue).toList());
    }

    @Test
    void elPdfYElExcelSalenConLasMismasCifras() throws Exception {
        long variante = producto("UNIDAD", false);
        comprar(variante, "10", null).andExpect(status().isOk());
        vender(variante, "2").andExpect(status().isOk());
        double ventas = ((Number) JsonPath.read(reporte(), "$.resumen.ventas")).doubleValue();

        byte[] pdf = archivo("pdf", LocalDate.now().minusDays(20), admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));

        byte[] excel = archivo("excel", LocalDate.now().minusDays(20), admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(excel))) {
            assertEquals(5, libro.getNumberOfSheets());
            for (String hoja : List.of("Ventas por día", "Productos")) {
                var filas = libro.getSheet(hoja);
                assertEquals(ventas, filas.getRow(filas.getLastRowNum()).getCell(2).getNumericCellValue(), 0.001, hoja);
            }
        }

        // Sin datos y por meses también salen
        for (String tipo : List.of("pdf", "excel")) {
            archivo(tipo, LocalDate.now().minusYears(1), admin).andExpect(status().isOk());
            pedir(HttpMethod.GET, "/api/reportes/" + tipo + "?desde=2020-01-01&hasta=2020-01-01", admin, null).andExpect(status().isOk());
            archivo(tipo, LocalDate.now(), vendedor).andExpect(status().isForbidden());
        }
        archivo("pdf", LocalDate.now().plusDays(1), admin).andExpect(status().isBadRequest());
    }

    String reporte() throws Exception {
        return pedir(HttpMethod.GET, "/api/reportes?desde=" + LocalDate.now() + "&hasta=" + LocalDate.now(), admin, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    ResultActions archivo(String tipo, LocalDate desde, String token) throws Exception {
        return pedir(HttpMethod.GET, "/api/reportes/" + tipo + "?desde=" + desde + "&hasta=" + LocalDate.now(), token, null);
    }

    void assertSubio(String antes, String despues, String campo, String cuanto) {
        BigDecimal a = new BigDecimal(JsonPath.read(antes, "$.resumen." + campo).toString());
        BigDecimal b = new BigDecimal(JsonPath.read(despues, "$.resumen." + campo).toString());
        assertEquals(0, new BigDecimal(cuanto).compareTo(b.subtract(a)), campo + ": " + b.subtract(a));
    }

    // ---------- pagos a proveedores ----------

    @Test
    void pagarAUnProveedorBajaLaDeudaYSaleDeDondeCorresponde() throws Exception {
        comprar(producto("UNIDAD", false), "4", null).andExpect(status().isOk()); // debe 20
        long compra = compras.findAll().getLast().getId();
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo(), digital = caja().getSaldoEsperadoDigital();
        BigDecimal aProveedores = pagadoProveedores();

        pagar(compra, "20.01", "BANCO", admin).andExpect(status().isBadRequest()).andExpect(content().string(containsString("20.00")));
        pagar(compra, "0", "BANCO", admin).andExpect(status().isBadRequest());
        pagar(compra, "5", "BANCO", vendedor).andExpect(status().isForbidden());

        pagar(compra, "12.50", "BANCO", admin).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("PARCIAL"));
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());

        pagar(compra, "7.50", "EFECTIVO_CAJA", admin).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("PAGADO"));
        assertEquals(efectivo.subtract(new BigDecimal("7.50")), caja().getSaldoEsperadoEfectivo());
        assertEquals(digital, caja().getSaldoEsperadoDigital());
        assertEquals(0, aProveedores.add(new BigDecimal("7.50")).compareTo(pagadoProveedores()));

        pagar(compra, "0.01", "BANCO", admin).andExpect(status().isBadRequest());
        pedir(HttpMethod.GET, "/api/compras/" + compra + "/pagos", admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].compra").doesNotExist());
    }

    @Test
    void anularUnPagoDevuelveLaDeudaYElEfectivoALaCajaAbierta() throws Exception {
        comprar(producto("UNIDAD", false), "4", null).andExpect(status().isOk()); // debe 20
        long compra = compras.findAll().getLast().getId();
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo(), aProveedores = pagadoProveedores();
        pagar(compra, "15", "EFECTIVO_CAJA", admin).andExpect(status().isOk());
        pagar(compra, "5", "BANCO", admin).andExpect(status().isOk());
        List<PagoProveedor> hechos = pagos.findByCompraId(compra);
        long deCaja = hechos.getFirst().getId(), deBanco = hechos.getLast().getId();

        anularPago(compra, deCaja, vendedor).andExpect(status().isForbidden());
        anularPago(compra + 1000, deCaja, admin).andExpect(status().isBadRequest());
        anularPago(compra, deBanco, admin).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("PARCIAL"));
        assertEquals(efectivo.subtract(new BigDecimal("15.00")), caja().getSaldoEsperadoEfectivo());

        anularPago(compra, deCaja, admin).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("DEUDA"))
                .andExpect(jsonPath("$.montoPagado").value(0.0));
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());
        assertEquals(0, aProveedores.compareTo(pagadoProveedores()));

        anularPago(compra, deCaja, admin).andExpect(status().isBadRequest()).andExpect(content().string(containsString("ya estaba anulado")));
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());
    }

    @Test
    void anularUnPagoDeUnaCajaYaCerradaNoTocaLaDeHoy() throws Exception {
        comprar(producto("UNIDAD", false), "4", null).andExpect(status().isOk());
        long compra = compras.findAll().getLast().getId();
        pagar(compra, "5", "EFECTIVO_CAJA", admin).andExpect(status().isOk());
        PagoProveedor pago = pagos.findByCompraId(compra).getFirst();
        pago.setFechaPago(caja().getFechaApertura().minusDays(1));
        pagos.save(pago);
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo();

        anularPago(compra, pago.getId(), admin).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("DEUDA"));
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());
    }

    ResultActions anularPago(long compra, long pago, String token) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras/" + compra + "/pagos/" + pago + "/anular", token, null);
    }

    @Test
    void sinEfectivoSuficienteNoSePagaNiSeCompra() throws Exception {
        long variante = producto("UNIDAD", false);
        comprar(variante, "1000", null).andExpect(status().isOk());
        Compra compra = compras.findAll().getLast();
        BigDecimal efectivo = caja().getSaldoEsperadoEfectivo();
        assertTrue(efectivo.compareTo(new BigDecimal("4000")) < 0);

        pagar(compra.getId(), "4000", "EFECTIVO_CAJA", admin).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("No alcanza el efectivo")));
        comprarEnEfectivo(variante, "4000", true).andExpect(status().isBadRequest());
        assertEquals(0, compra.deuda().compareTo(compras.findById(compra.getId()).orElseThrow().deuda()));
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());
        assertStock(variante, "1000");

        comprarEnEfectivo(variante, "3", false).andExpect(status().isOk());
        assertEquals(efectivo, caja().getSaldoEsperadoEfectivo());
        comprarEnEfectivo(variante, "3", true).andExpect(status().isOk());
        assertEquals(efectivo.subtract(new BigDecimal("3.00")), caja().getSaldoEsperadoEfectivo());
    }

    @Test
    void dosPagosALaVezNoSePisan() throws Exception {
        comprar(producto("UNIDAD", false), "4", null).andExpect(status().isOk());
        Compra una = compras.findAll().getLast(), otra = compras.findById(una.getId()).orElseThrow();
        una.setMontoPagado(BigDecimal.TEN);
        compras.save(una);
        otra.setMontoPagado(BigDecimal.TEN);
        assertThrows(ObjectOptimisticLockingFailureException.class, () -> compras.save(otra));
    }

    BigDecimal pagadoProveedores() {
        return caja().getPagadoProveedores() == null ? BigDecimal.ZERO : caja().getPagadoProveedores();
    }

    ResultActions pagar(long compra, String monto, String metodo, String token) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras/" + compra + "/pagos", token,
                "{\"monto\":%s,\"metodoPago\":\"%s\"}".formatted(monto, metodo));
    }

    ResultActions comprarEnEfectivo(long variante, String pagado, boolean saleDeCaja) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras", admin, """
                {"proveedorId":%d,"fechaCompra":"%s","montoPagado":%s,"metodoPago":"EFECTIVO","saleDeCaja":%s,"detalles":[{"varianteId":%d,"cantidad":1000,"costoUnitario":5}]}
                """.formatted(proveedorId, LocalDate.now(), pagado, saleDeCaja, variante));
    }

    /** Al comprar no se acepta algo ya vencido: se compra vigente y se deja pasar su fecha. */
    void vencer(long variante, String vence) {
        LoteProducto lote = lotes.findAll().stream()
                .filter(l -> l.getVariante().getId() == variante && vence.equals(String.valueOf(l.getFechaVencimiento()))).findFirst().orElseThrow();
        lote.setFechaVencimiento(LocalDate.parse(VENCIDO));
        lotes.save(lote);
    }

    ResultActions comprar(long variante, String cantidad, String vence) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras", admin, """
                {"proveedorId":%d,"fechaCompra":"%s","detalles":[{"varianteId":%d,"cantidad":%s,"costoUnitario":%s,"fechaVencimiento":%s}]}
                """.formatted(proveedorId, LocalDate.now(), variante, cantidad, variantes.findById(variante).orElseThrow().getFactorConversion().compareTo(BigDecimal.ONE) > 0 ? "100" : "5", texto(vence)));
    }

    String item(long variante, String cantidad) {
        return """
                {"varianteId":%d,"tipoItem":"PRODUCTO","cantidad":%s,"precioUnitarioPactado":10,"tipoPrecio":"PUBLICO"}""".formatted(variante, cantidad);
    }

    ResultActions vender(long variante, String cantidad) throws Exception {
        BigDecimal total = new BigDecimal(cantidad).multiply(BigDecimal.TEN);
        return pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":%s,"descuentoGlobal":0,"detalles":[%s],"pagos":[{"monto":%s,"metodoPago":"EFECTIVO"}]}
                """.formatted(total, item(variante, cantidad), total));
    }

    ResultActions vender(long variante, String cantidad, String precio, String metodo) throws Exception {
        BigDecimal total = new BigDecimal(cantidad).multiply(new BigDecimal(precio));
        return pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"montoTotal":%s,"detalles":[%s],"pagos":[{"monto":%s,"metodoPago":"%s"}]}
                """.formatted(total, item(variante, cantidad).replace("Pactado\":10", "Pactado\":" + precio), total, metodo));
    }

    ResultActions fiar(Long cliente, long variante, int cantidad) throws Exception {
        return pedir(HttpMethod.POST, "/api/ventas", vendedor, """
                {"clienteId":%s,"montoTotal":%d,"detalles":[%s],"pagos":[]}
                """.formatted(cliente, cantidad * 10, item(variante, "" + cantidad)));
    }

    ResultActions abonar(long cliente, String monto, String metodo) throws Exception {
        return pedir(HttpMethod.POST, "/api/clientes/" + cliente + "/abono", vendedor,
                "{\"monto\":%s,\"metodoPago\":\"%s\"}".formatted(monto, metodo));
    }

    long cliente(String limite) throws Exception {
        String json = pedir(HttpMethod.POST, "/api/clientes", admin, "{\"nombreCompleto\":\"Rosa Quispe\",\"limiteCredito\":" + limite + "}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    long idVenta(ResultActions venta) throws Exception {
        return ((Number) JsonPath.read(venta.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    ResultActions anular(long venta, String token) throws Exception {
        return pedir(HttpMethod.POST, "/api/ventas/" + venta + "/anular", token, "{\"motivo\":\"Error\"}");
    }

    ResultActions devolver(long venta, long linea, String cantidad, String vista, String token) throws Exception {
        return pedir(HttpMethod.POST, "/api/ventas/" + venta + "/devolver", token,
                "{\"detalleId\":%d,\"cantidad\":%s,\"devueltaVista\":%s,\"motivo\":\"No le quedó\"}".formatted(linea, cantidad, vista));
    }

    /** El reporte de descuentos y el de ganancias deben decir lo mismo. */
    BigDecimal descontadoHoy() throws Exception {
        String rango = "?desde=" + LocalDate.now() + "&hasta=" + LocalDate.now();
        String tablas = pedir(HttpMethod.GET, "/api/reportes/tablas/descuentos" + rango, admin, null).andReturn().getResponse().getContentAsString();
        String ganancias = pedir(HttpMethod.GET, "/api/reportes" + rango, admin, null).andReturn().getResponse().getContentAsString();
        BigDecimal total = new BigDecimal(JsonPath.read(tablas, "$.tarjetas[0].valor").toString());
        assertEquals(0, total.compareTo(new BigDecimal(JsonPath.read(ganancias, "$.resumen.descuentos").toString())));
        return total;
    }

    BigDecimal vendidoHoy() throws Exception {
        String json = pedir(HttpMethod.GET, "/api/dashboard/resumen", admin, null).andReturn().getResponse().getContentAsString();
        return new BigDecimal(JsonPath.read(json, "$.totalVentasHoy").toString());
    }

    List<String> stocks(long variante) {
        return lotesDe(variante).stream().map(l -> l.getStockActual().toString()).toList();
    }

    ArqueoCaja caja() {
        return cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).orElseThrow();
    }

    ResultActions ingresar(long variante, String cantidad, String vence) throws Exception {
        return pedir(HttpMethod.POST, "/api/productos/lotes", admin,
                "{\"varianteId\":%d,\"cantidad\":%s,\"fechaVencimiento\":%s}".formatted(variante, cantidad, texto(vence)));
    }

    ResultActions corregir(long lote, String real, String vista, String motivo) throws Exception {
        return pedir(HttpMethod.PUT, "/api/productos/lotes/" + lote, admin,
                "{\"cantidadReal\":%s,\"cantidadVista\":%s,\"motivo\":\"%s\"}".formatted(real, vista, motivo));
    }

    String texto(String valor) {
        return valor == null ? "null" : "\"" + valor + "\"";
    }

    List<LoteProducto> lotesDe(long variante) {
        return lotes.findAll().stream().filter(l -> l.getVariante().getId() == variante).toList();
    }

    void assertStock(long variante, String esperado) {
        BigDecimal suma = lotesDe(variante).stream().map(LoteProducto::getStockActual).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal(esperado).compareTo(suma), "lotes: " + suma);
    }

    void verificarTotal(long variante, String esperado) {
        BigDecimal total = productos.findById(variantes.findById(variante).orElseThrow().getProducto().getId()).orElseThrow().getStock();
        assertEquals(0, new BigDecimal(esperado).compareTo(total), "producto: " + total);
    }
}
