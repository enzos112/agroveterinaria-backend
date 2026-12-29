package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** No usa la caja ni crea al vendedor: StockYSeguridadTests prepara los suyos solo si faltan. */
@SpringBootTest
@AutoConfigureMockMvc
class ProductosYComprasTests {

    static final String VENCE = LocalDate.now().plusYears(1).toString();
    static final String VENCIDO = LocalDate.now().minusDays(1).toString();

    @Autowired MockMvc mvc;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired UnidadMedidaRepository unidades;
    @Autowired ProveedorRepository proveedores;
    @Autowired ProductoRepository productos;
    @Autowired VarianteProductoRepository variantes;
    @Autowired LoteProductoRepository lotes;
    @Autowired CompraRepository compras;
    @Autowired ArqueoCajaRepository cajas;
    @Autowired EntityManagerFactory emf;

    /** Un producto por kilo (cuesta 5, se vende a 10) que llega en saco de 30 (se vende a 400). */
    record Alimento(long id, long kilo, long saco, String nombre, String codigo, Producto datos) {}

    String admin;

    @BeforeEach
    void entrar() throws Exception {
        admin = JsonPath.read(leer(pedir(HttpMethod.POST, "/api/auth/login", "{\"nombreUsuario\":\"admin\",\"contrasena\":\"clave-de-prueba\"}")), "$.token");
    }

    // ---------- búsqueda y listado ----------

    @Test
    void seBuscaPorNombreOPorCodigoDeBarrasExacto() throws Exception {
        Alimento a = alimento(unico());
        buscar(a.codigo()).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(a.id()));
        buscar(" " + a.codigo() + " ").andExpect(jsonPath("$", hasSize(1)));
        buscar(a.codigo().substring(1)).andExpect(jsonPath("$", hasSize(0)));
        buscar(a.nombre().substring(1).toLowerCase()).andExpect(jsonPath("$", hasSize(1)));
        buscar("%" + a.nombre()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void laMedidaDistingueLosTamanosYNoVaEnLoQueSeVendeAGranel() throws Exception {
        String nombre = unico();
        conMedida(nombre, "UNIDAD", "500 ML").andExpect(status().isOk());
        conMedida(nombre, "UNIDAD", "250 ML").andExpect(status().isOk());
        buscar(nombre).andExpect(jsonPath("$[*].nombre", contains(nombre + " 250 ML", nombre + " 500 ML")))
                .andExpect(jsonPath("$[*].nombreBase", contains(nombre, nombre)));
        for (String termino : List.of(nombre + " 500", nombre.toLowerCase() + " 500ml", nombre + " 500 ML")) {
            buscar(termino).andExpect(jsonPath("$[*].medida", contains("500 ML")))
                    .andExpect(jsonPath("$[0].presentaciones[0].nombreCompleto", startsWith(nombre + " 500 ML - ")));
        }
        for (String mala : List.of("500", "500ML", "0 ML", "500 SACOS", "")) conMedida(unico(), "UNIDAD", mala).andExpect(status().isBadRequest());
        conMedida(unico(), "KILOGRAMO", "50 KG").andExpect(status().isOk()).andExpect(jsonPath("$.medida").value(nullValue()));
    }

    @Test
    void laBusquedaSaleOrdenadaPorNombre() throws Exception {
        String prefijo = unico();
        alimento(prefijo + " B");
        alimento(prefijo + " A");
        buscar(prefijo).andExpect(jsonPath("$[*].nombre", contains(prefijo + " A", prefijo + " B")));
    }

    @Test
    void elProductoSaleConSusLotesCostosYVencidos() throws Exception {
        Alimento a = alimento(unico());
        ingresar(a.kilo(), "2", null);
        comprar(linea(a.kilo(), "4", "5", VENCIDO)).andExpect(status().isBadRequest()).andExpect(content().string(containsString("ya pasó")));
        comprar(linea(a.kilo(), "4", "5", LocalDate.now().toString())).andExpect(status().isOk());
        vencer(a.kilo(), LocalDate.now().toString());
        comprar(linea(a.saco(), "2", "100", VENCE)).andExpect(status().isOk()); // 3.33 el kilo; el saco vale 100, no 99.90
        ingresar(a.kilo(), "3", VENCE);
        ingresar(a.kilo(), "1", VENCE);
        List<Long> l = lotes.findAll().stream().filter(x -> x.getVariante().getProducto().getId() == a.id()).map(LoteProducto::getId).toList();

        String marca = a.datos().getMarca().getNombre();
        String esperado = """
                {"id":%d,"nombre":"%s","nombreBase":"%s","medida":null,"descripcion":null,"categoria":"%s","marca":"%s","tieneVencimiento":false,
                 "precioVenta":10.00,"precioCompra":3.33,"stock":66.000,"stockMinimo":5,"unidadMedidaId":%d,"unidadMedida":"KILOGRAMO",
                 "proveedorId":%d,"codigoBarras":"%s","presentaciones":[
                  {"id":%d,"nombre":"KILOGRAMO","nombreCompleto":"%s - %s (KILOGRAMO)","factorConversion":1.00,"precioVenta":10.00,
                   "precioMayorista":null,"margen":null,"precioMinimo":3.33,"stockMinimoAlerta":5.00,"stockActual":6.00,"stockVencido":4.00,"unidad":"KG",
                   "sePuedeAbrir":false,"stockBajo":false,"fechaVencimientoMasProxima":"%s","lotes":[
                    {"id":%d,"fechaVencimiento":"%s","stock":4.00},{"id":%d,"fechaVencimiento":"%s","stock":3.00},
                    {"id":%d,"fechaVencimiento":"%s","stock":1.00},{"id":%d,"fechaVencimiento":null,"stock":2.00}]},
                  {"id":%d,"nombre":"SACO","nombreCompleto":"%s - %s (SACO)","factorConversion":30.00,"precioVenta":400.00,
                   "precioMayorista":null,"margen":null,"precioMinimo":100.00,"stockMinimoAlerta":5.00,"stockActual":2.00,"stockVencido":0,"unidad":"UNIDAD",
                   "sePuedeAbrir":true,"stockBajo":true,"fechaVencimientoMasProxima":"%s","lotes":[
                    {"id":%d,"fechaVencimiento":"%s","stock":2.00}]}]}
                """.formatted(a.id(), a.nombre(), a.nombre(), a.datos().getCategoria().getNombre(), marca, a.datos().getUnidadMedida().getId(),
                a.datos().getProveedor().getId(), a.codigo(), a.kilo(), a.nombre(), marca, VENCIDO, l.get(1), VENCIDO, l.get(3), VENCE,
                l.get(4), VENCE, l.get(0), a.saco(), a.nombre(), marca, VENCE, l.get(2), VENCE);
        buscar(a.nombre()).andExpect(content().json("[" + esperado + "]", JsonCompareMode.STRICT));
        String pagina = leer(pedir(HttpMethod.GET, "/api/productos?size=1&sort=id,desc", null));
        assertEquals(a.id(), ((Number) JsonPath.read(pagina, "$.content[0].id")).longValue());
        pedir(HttpMethod.GET, "/api/productos?size=1&sort=id,desc", null)
                .andExpect(jsonPath("$.content[0].presentaciones[0].lotes[*].id", contains(l.get(1).intValue(), l.get(3).intValue(), l.get(4).intValue(), l.get(0).intValue())))
                .andExpect(jsonPath("$.totalElements").value(productos.count()));
    }

    @Test
    void lasConsultasNoCrecenConLosProductos() throws Exception {
        String prefijo = unico();
        for (int i = 0; i < 5; i++) conStockYCompra(prefijo + i);
        long buscar5 = consultas("/api/productos/buscar?termino=" + prefijo), variantes5 = consultas("/api/variantes/buscar");
        for (int i = 5; i < 30; i++) conStockYCompra(prefijo + i);
        long buscar30 = consultas("/api/productos/buscar?termino=" + prefijo), variantes30 = consultas("/api/variantes/buscar");
        long pagina5 = consultas("/api/productos?size=5&sort=id,desc"), pagina30 = consultas("/api/productos?size=30&sort=id,desc");
        String medido = "buscar %d/%d, página %d/%d, variantes %d/%d".formatted(buscar5, buscar30, pagina5, pagina30, variantes5, variantes30);
        System.out.println("Consultas con 5 y 30 productos: " + medido);
        assertTrue(buscar5 == buscar30 && pagina5 == pagina30 && variantes5 == variantes30, medido);
    }

    // ---------- compras ----------

    @Test
    void laListaParaComprarTraePrecioYContenido() throws Exception {
        Alimento a = alimento(unico());
        String saco = "$[?(@.id == " + a.saco() + ")]";
        pedir(HttpMethod.GET, "/api/variantes/buscar", null).andExpect(status().isOk())
                .andExpect(jsonPath(saco + ".precioVenta", contains(400.0))).andExpect(jsonPath(saco + ".factorConversion", contains(30.0)))
                .andExpect(jsonPath(saco + ".codigoBarra", contains(a.codigo()))).andExpect(jsonPath(saco + ".precioCompra", contains(5.0)))
                .andExpect(jsonPath(saco + ".tieneVencimiento", contains(false)))
                .andExpect(jsonPath(saco + ".nombreCompleto", contains(a.nombre() + " - SACO")));
    }

    @Test
    void laCompraAvisaQuePreciosQuedaronBajoElCosto() throws Exception {
        Alimento a = alimento(unico());
        comprar(linea(a.saco(), "1", "300", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber()).andExpect(jsonPath("$.preciosBajos", hasSize(0))); // 10 el kilo: justo

        // Un saco más caro deja bajo al kilo, y un kilo más caro deja bajo al saco
        comprar(linea(a.saco(), "1", "330", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.preciosBajos", hasSize(1)))
                .andExpect(jsonPath("$.preciosBajos[0].varianteId").value(a.kilo()))
                .andExpect(jsonPath("$.preciosBajos[0].nombre").value(a.nombre() + " (KILOGRAMO)"))
                .andExpect(jsonPath("$.preciosBajos[0].precioVenta").value(10.0)).andExpect(jsonPath("$.preciosBajos[0].costo").value(11.0));
        comprar(linea(a.kilo(), "1", "14", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.preciosBajos[*].varianteId", contains((int) a.kilo(), (int) a.saco())))
                .andExpect(jsonPath("$.preciosBajos[1].costo").value(420.0));
    }

    @Test
    void elPrecioDeVentaSePuedeCambiarAlComprar() throws Exception {
        Alimento a = alimento(unico());
        comprar(linea(a.kilo(), "1", "12", null), precios(a.kilo(), "11.99")).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("(KILOGRAMO) cuesta S/ 12.00. No se puede vender a S/ 11.99")));
        // La segunda línea sube el costo del kilo que la primera dejaba bien
        comprar(linea(a.kilo(), "1", "12", null) + "," + linea(a.saco(), "1", "420", null), precios(a.kilo(), "13")).andExpect(status().isBadRequest());
        comprar(linea(a.kilo(), "1", "12", null), precios(a.kilo(), "13.001")).andExpect(status().isBadRequest());
        comprar(linea(a.kilo(), "1", "12", null), precios(a.kilo(), "0")).andExpect(status().isBadRequest());
        comprar(linea(a.kilo(), "1", "12", null), precios(alimento(unico()).kilo(), "13")).andExpect(status().isBadRequest());
        verificarPrecios(a, "5", "10", "10", "400");
        assertEquals(0, lotes.findByVarianteId(a.kilo()).size());

        comprar(linea(a.kilo(), "1", "12", null), precios(a.kilo(), "12")).andExpect(status().isOk()).andExpect(jsonPath("$.preciosBajos", hasSize(0)));
        verificarPrecios(a, "12", "12", "12", "400");
        comprar(linea(a.saco(), "1", "420", null), precios(a.saco(), "450")).andExpect(status().isOk())
                .andExpect(jsonPath("$.preciosBajos[*].varianteId", contains((int) a.kilo())));
        verificarPrecios(a, "14", "12", "12", "450");
        // Se compra por saco y también se le cambia el precio al kilo
        comprar(linea(a.saco(), "1", "450", null), "\"precios\":{\"%d\":17,\"%d\":480},".formatted(a.kilo(), a.saco())).andExpect(status().isOk()).andExpect(jsonPath("$.preciosBajos", hasSize(0)));
        verificarPrecios(a, "15", "17", "17", "480");

        // Cada cambio queda guardado, también el del kilo que no se compró
        pedir(HttpMethod.GET, "/api/reportes/precios?varianteId=" + a.kilo() + "&meses=1", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.cambios[*].costo", contains(5.0, 12.0, 14.0, 15.0)))
                .andExpect(jsonPath("$.cambios[*].precioVenta", contains(10.0, 12.0, 12.0, 17.0)))
                .andExpect(jsonPath("$.tabla.secciones[3].filas[0][1]").value("Compra")).andExpect(jsonPath("$.tabla.secciones[3].filas[0][6]").value(2.0));
    }

    @Test
    void elFleteSaleEnGastosYSoloTocaLaCajaSiSePide() throws Exception {
        Alimento a = alimento(unico());
        long id = numero(leer(comprar(linea(a.kilo(), "1", "5", null), "\"costoFlete\":7.5,")), "$.id");
        pedir(HttpMethod.GET, "/api/gastos", null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.compraId == " + id + ")].monto", contains(7.5)))
                .andExpect(jsonPath("$[?(@.compraId == " + id + ")].categoria", contains("TRANSPORTE")));
        boolean mia = cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).isEmpty();
        if (mia) leer(pedir(HttpMethod.POST, "/api/arqueos/abrir", "{\"saldoInicialEfectivo\":100}"));
        BigDecimal antes = cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).orElseThrow().getSaldoEsperadoEfectivo();
        comprar(linea(a.kilo(), "1", "5", null), "\"costoFlete\":7.5,\"fleteDeCaja\":true,").andExpect(status().isOk());
        ArqueoCaja caja = cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).orElseThrow();
        if (mia) cajas.delete(caja); // las demás pruebas abren la suya
        assertEquals(0, antes.subtract(new BigDecimal("7.5")).compareTo(caja.getSaldoEsperadoEfectivo()));
    }

    @Test
    void laDeudaConElProveedorTraeLosProductosDeCadaCompra() throws Exception {
        Alimento a = alimento(unico());
        long proveedor = proveedores.findAll().getFirst().getId();
        long debe = numero(leer(comprar(linea(a.kilo(), "2", "5", null) + "," + linea(a.saco(), "1", "150", null))), "$.id");
        long pagada = numero(leer(comprar(linea(a.kilo(), "1", "5", null), "\"montoPagado\":5,")), "$.id");
        pedir(HttpMethod.GET, "/api/compras/deudas/" + proveedor, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.compra.id == " + debe + ")].productos[*].presentacion", contains("KILOGRAMO", "SACO")))
                .andExpect(jsonPath("$[?(@.compra.id == " + pagada + ")]", hasSize(0)));
    }

    @Test
    void pagarTodoNoDejaDeudaDeFracciones() throws Exception {
        Alimento a = alimento(unico());
        // 3.33 × 3.35 = 11.1555: la pantalla muestra 11.20 y se paga completo
        verificarPago(linea(a.kilo(), "3.33", "3.35", null), "11.2", "11.20", Compra.EstadoPagoCompra.PAGADO);
        // 0.25 × 5.01 = 1.2525 dos veces: 2.505, no 1.30 + 1.30
        String dos = linea(a.kilo(), "0.25", "5.01", null) + "," + linea(a.kilo(), "0.25", "5.01", null);
        verificarPago(dos, "2.5", "2.50", Compra.EstadoPagoCompra.PAGADO);
        verificarPago(dos, "2.4", "2.50", Compra.EstadoPagoCompra.PARCIAL);
        verificarPago(dos, "0", "2.50", Compra.EstadoPagoCompra.DEUDA);
        comprar(dos, "\"montoPagado\":2.6,").andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("pasa del total de la mercadería, que es S/ 2.50")));
    }

    @Test
    void laCompraRechazaLoQueLaPantallaNoDejaPasar() throws Exception {
        Alimento a = alimento(unico());
        long antes = compras.count();
        String bien = linea(a.kilo(), "1", "5", null);
        for (String extra : List.of("\"costoFlete\":-1,", "\"costoFlete\":1.001,", "\"montoPagado\":-1,",
                "\"numeroDocumento\":\"" + "9".repeat(51) + "\",", "\"fechaCompra\":\"" + LocalDate.now().plusDays(1) + "\",")) {
            comprar(bien, extra).andExpect(status().isBadRequest());
        }
        for (String mal : List.of(linea(a.kilo(), "1.001", "5", null), linea(a.kilo(), "1", "5.001", null),
                bien.replace("}", ",\"bonificacion\":0.001}"), bien.replace("}", ",\"bonificacion\":-1}"))) {
            comprar(mal).andExpect(status().isBadRequest());
        }
        assertEquals(antes, compras.count());
        comprar(bien.replace("}", ",\"bonificacion\":0.25}"), "\"costoFlete\":1.50,\"numeroDocumento\":\"" + "9".repeat(50) + "\",").andExpect(status().isOk());
    }

    @Test
    void lasPresentacionesAceptanDosDecimalesComoMaximo() throws Exception {
        Alimento a = alimento(unico());
        String datos = "{\"productoId\":%d,\"nombreVariante\":\"BOLSA\",\"precioVentaPublico\":%s,\"factorConversion\":%s,\"stockMinimoAlerta\":1}";
        for (Object[] mal : List.of(new Object[]{"50.001", "2.5"}, new Object[]{"50", "2.505"})) {
            pedir(HttpMethod.POST, "/api/productos/variantes", datos.formatted(a.id(), mal[0], mal[1])).andExpect(status().isBadRequest());
        }
        pedir(HttpMethod.POST, "/api/productos/variantes", datos.formatted(a.id(), "50.25", "2.55")).andExpect(status().isOk());
    }

    String precios(long variante, String precio) {
        return "\"precios\":{\"" + variante + "\":" + precio + "},";
    }

    void verificarPago(String lineas, String pagado, String total, Compra.EstadoPagoCompra estado) throws Exception {
        long id = numero(leer(comprar(lineas, "\"montoPagado\":" + pagado + ",")), "$.id");
        Compra compra = compras.findById(id).orElseThrow();
        assertEquals(new BigDecimal(total), compra.getCostoTotalProductos());
        assertEquals(estado, compra.getEstadoPago());
        assertEquals(estado == Compra.EstadoPagoCompra.PAGADO, compra.deuda().signum() == 0);
    }

    void verificarPrecios(Alimento a, String costo, String venta, String kilo, String saco) {
        Producto p = productos.findById(a.id()).orElseThrow();
        List<BigDecimal> hay = List.of(p.getPrecioCompra(), p.getPrecioVenta(),
                variantes.findById(a.kilo()).orElseThrow().getPrecioVentaPublico(), variantes.findById(a.saco()).orElseThrow().getPrecioVentaPublico());
        assertEquals(List.of(costo, venta, kilo, saco), hay.stream().map(x -> x.stripTrailingZeros().toPlainString()).toList());
    }

    // ---------- ayudas ----------

    String unico() {
        return "Q" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    ResultActions pedir(HttpMethod metodo, String ruta, String cuerpo) throws Exception {
        var pedido = request(metodo, ruta).contentType(MediaType.APPLICATION_JSON);
        if (admin != null) pedido.header("Authorization", "Bearer " + admin);
        if (cuerpo != null) pedido.content(cuerpo);
        return mvc.perform(pedido);
    }

    String leer(ResultActions respuesta) throws Exception {
        return respuesta.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    ResultActions buscar(String termino) throws Exception {
        return mvc.perform(request(HttpMethod.GET, "/api/productos/buscar").param("termino", termino).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
    }

    long consultas(String ruta) throws Exception {
        Statistics cuenta = emf.unwrap(SessionFactory.class).getStatistics();
        cuenta.setStatisticsEnabled(true);
        try {
            cuenta.clear();
            leer(pedir(HttpMethod.GET, ruta, null));
            return cuenta.getPrepareStatementCount();
        } finally {
            cuenta.setStatisticsEnabled(false);
        }
    }

    /** Cada uno con su propia categoría, marca y proveedor, para que se note si se cargan de uno en uno. */
    Alimento alimento(String nombre) throws Exception {
        Categoria c = new Categoria();
        c.setNombre(unico());
        Marca m = new Marca();
        m.setNombre(unico());
        UnidadMedida u = unidades.findAll().stream().filter(x -> x.getNombre().equals("KILOGRAMO")).findFirst().orElseGet(() -> {
            UnidadMedida nueva = new UnidadMedida();
            nueva.setNombre("KILOGRAMO");
            nueva.setAbreviatura("KI");
            return unidades.save(nueva);
        });
        Proveedor p = new Proveedor();
        p.setNombreEmpresa(unico());
        p.setRuc("20" + UUID.randomUUID().toString().replaceAll("\\D", "").concat("000000000").substring(0, 9));
        p.setTelefono("912345678");
        String codigo = "775" + unico();
        String json = leer(pedir(HttpMethod.POST, "/api/productos", """
                {"nombre":"%s","codigoBarras":"%s","tieneVencimiento":false,"categoriaId":%d,"marcaId":%d,"unidadMedidaId":%d,"proveedorId":%d,
                 "precioCompra":5,"precioVenta":10,"envase":{"nombre":"SACO","contenido":30,"precioVenta":400}}
                """.formatted(nombre, codigo, categorias.save(c).getId(), marcas.save(m).getId(), u.getId(), proveedores.save(p).getId())));
        long id = numero(json, "$.id");
        return new Alimento(id, numero(json, "$.presentaciones[0].id"), numero(json, "$.presentaciones[1].id"), nombre, codigo,
                productos.findById(id).orElseThrow());
    }

    ResultActions conMedida(String nombre, String unidad, String medida) throws Exception {
        Producto base = alimento(unico()).datos();
        UnidadMedida u = unidades.findAll().stream().filter(x -> x.getNombre().equals(unidad)).findFirst().orElseGet(() -> {
            UnidadMedida nueva = new UnidadMedida();
            nueva.setNombre(unidad);
            nueva.setAbreviatura("UN");
            return unidades.save(nueva);
        });
        return pedir(HttpMethod.POST, "/api/productos", """
                {"nombre":"%s","medida":"%s","tieneVencimiento":false,"categoriaId":%d,"marcaId":%d,"unidadMedidaId":%d,"precioCompra":5,"precioVenta":10}
                """.formatted(nombre, medida, base.getCategoria().getId(), base.getMarca().getId(), u.getId()));
    }

    void conStockYCompra(String nombre) throws Exception {
        Alimento a = alimento(nombre);
        comprar(linea(a.saco(), "1", "100", VENCE) + "," + linea(a.kilo(), "1", "4", null)).andExpect(status().isOk());
    }

    long numero(String json, String ruta) {
        return ((Number) JsonPath.read(json, ruta)).longValue();
    }

    /** Al comprar no se acepta algo ya vencido: se compra vigente y se deja pasar su fecha. */
    void vencer(long variante, String vence) {
        LoteProducto lote = lotes.findAll().stream()
                .filter(l -> l.getVariante().getId() == variante && vence.equals(String.valueOf(l.getFechaVencimiento()))).findFirst().orElseThrow();
        lote.setFechaVencimiento(LocalDate.parse(VENCIDO));
        lotes.save(lote);
    }

    String linea(long variante, String cantidad, String costo, String vence) {
        return "{\"varianteId\":%d,\"cantidad\":%s,\"costoUnitario\":%s,\"fechaVencimiento\":%s}"
                .formatted(variante, cantidad, costo, vence == null ? "null" : "\"" + vence + "\"");
    }

    ResultActions comprar(String lineas) throws Exception {
        return comprar(lineas, "");
    }

    /** extra: más campos de la compra, cada uno con su coma al final. */
    ResultActions comprar(String lineas, String extra) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras", "{%s\"proveedorId\":%d,%s\"detalles\":[%s]}".formatted(extra,
                proveedores.findAll().getFirst().getId(), extra.contains("fechaCompra") ? "" : "\"fechaCompra\":\"" + LocalDate.now() + "\",", lineas));
    }

    void ingresar(long variante, String cantidad, String vence) throws Exception {
        leer(pedir(HttpMethod.POST, "/api/productos/lotes", "{\"varianteId\":%d,\"cantidad\":%s,\"fechaVencimiento\":%s}"
                .formatted(variante, cantidad, vence == null ? "null" : "\"" + vence + "\"")));
    }
}
