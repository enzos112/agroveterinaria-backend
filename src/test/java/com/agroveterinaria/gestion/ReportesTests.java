package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** La base se comparte con las otras pruebas: aquí se usan fechas de años en que nadie más escribe, o nombres únicos. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportesTests {

    static final List<String> TIPOS = List.of("ventas", "descuentos", "stock", "inventario", "ajustes", "compras", "caja", "clientes");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired EntityManagerFactory fabrica;
    @Autowired PasswordEncoder encoder;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired UnidadMedidaRepository unidades;
    @Autowired ProveedorRepository proveedores;
    @Autowired ProductoRepository productos;
    @Autowired VarianteProductoRepository variantes;
    @Autowired LoteProductoRepository lotes;
    @Autowired AjusteStockRepository ajustes;
    @Autowired CompraRepository compras;
    @Autowired DetalleCompraRepository detallesCompra;
    @Autowired PagoProveedorRepository pagosProveedor;
    @Autowired ServicioRepository servicios;
    @Autowired ClienteRepository clientes;
    @Autowired VentaRepository ventas;
    @Autowired DetalleVentaRepository detalles;
    @Autowired PagoVentaRepository pagos;
    @Autowired DevolucionRepository devoluciones;
    @Autowired ArqueoCajaRepository cajas;
    @Autowired GastoRepository gastos;

    String admin, vendedor;
    Usuario vende;
    Proveedor proveedor;

    /** Lo mismo que prepara StockYSeguridadTests, porque cualquiera de las dos puede correr primero. */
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

            caja(LocalDateTime.now(), null, "100", "100", "0", null);
        }
        vende = usuarios.findByNombreUsuario("vende").orElseThrow();
        proveedor = proveedores.findAll().getFirst();
        admin = entrar("admin", "clave-de-prueba");
        vendedor = entrar("vende", "clave");
    }

    // ---------- cada reporte ----------

    @Test
    void inventarioValorizaElStockYAvisaQueReponer() throws Exception {
        JsonNode antes = ver("inventario", null);
        LocalDate hoy = LocalDate.now();
        // Cuesta 5 el kilo; el saco de 50 se compró a 250.10 y ese es su costo exacto
        VarianteProducto kilo = producto("=ALIMENTO " + unico(), "5", "8", 20, "KG");
        VarianteProducto saco = presentacion(kilo, "50", "300", "3");
        comprar(LocalDate.of(2023, 1, 1), saco, "2", "250.10", "0", "0");
        String nombre = kilo.getProducto().getNombre();
        lote(kilo, "4", hoy.plusDays(30));
        lote(kilo, "3", hoy.minusDays(2));
        lote(saco, "2", null);
        VarianteProducto poco = producto(unico(), "2", "3", 10, "UNIDAD");
        lote(poco, "7.5", hoy.plusDays(31));
        // Dos lotes de medio céntimo: por separado suman 0.02 y juntos 0.01
        VarianteProducto centimos = producto(unico(), "0.01", "0.02", 0, "KG");
        lote(centimos, "0.5", hoy.plusDays(40));
        lote(centimos, "0.5", hoy.plusDays(50));
        VarianteProducto nada = producto(unico(), "2", "3", 1, "UNIDAD");

        JsonNode r = ver("inventario", null);
        // 4 × 5 + 2 × 250.10 + 7.5 × 2 + 0.02, sin los 3 kilos vencidos
        assertSubio(antes, r, "Valor al costo", "535.22");
        assertSubio(antes, r, "Valor a precio de venta", "654.52");
        assertSubio(antes, r, "Ganancia posible", "119.30");
        assertSubio(antes, r, "Productos por reponer", "2");
        assertSubio(antes, r, "Vencido", "15");

        // El kilo suelto está bajo su propio mínimo (5), pero con los sacos el producto no se compra
        assertFila(r, "Stock por presentación", nombre, "{\"Stock\":4,\"Mínimo\":5,\"Estado\":\"Bajo\",\"Costo c/u\":5,\"Margen\":0.375,\"Valor al costo\":20}");
        assertFila(r, "Stock por presentación", poco.getProducto().getNombre(), "{\"Stock\":7.5,\"Mínimo\":10,\"Estado\":\"Bajo\",\"Marca\":\"%s\",\"Proveedor\":null}"
                .formatted(poco.getProducto().getMarca().getNombre()));
        assertFila(r, "Stock por presentación", nada.getProducto().getNombre(), "{\"Stock\":0,\"Estado\":\"Agotado\",\"Valor al costo\":0}");
        assertTrue(filas(r, "Por reponer", nombre).isEmpty());
        assertFila(r, "Por reponer", poco.getProducto().getNombre(), "{\"Stock\":7.5,\"Mínimo\":10,\"Falta\":2.5,\"Costo estimado\":5}");

        List<JsonNode> suyos = filas(r, "Lotes", nombre);
        assertEquals(List.of("Vencido", "Por vencer", "No vence"), suyos.stream().map(f -> f.get(8).asText()).toList());
        assertEquals(-2, suyos.getFirst().get(5).asInt());
        assertTrue(suyos.getLast().get(5).isNull());
        assertFila(r, "Lotes", poco.getProducto().getNombre(), "{\"Días para vencer\":31,\"Estado\":\"Vigente\"}");
        assertCifra(tarjeta(r, "Valor al costo").add(tarjeta(r, "Vencido")).toString(), total(r, "Lotes", "Valor al costo"));

        // El costo es el mismo que muestra la pantalla
        String pantalla = pedir("/api/productos/buscar?termino=" + nombre.substring(1), admin).andReturn().getResponse().getContentAsString();
        assertEquals(250.10, ((Number) JsonPath.read(pantalla, "$[0].presentaciones[1].precioMinimo")).doubleValue());
        assertEquals("250.1", filas(r, "Stock por presentación", nombre).getLast().get(10).asText());
        verificarArchivos("inventario", "");

        // Para pedir: una fila por producto, sin contar lo vencido, y lo agotado primero
        JsonNode stock = ver("stock", null);
        assertEquals(List.of("20 32", "500.2 600"), filas(stock, "Todo el inventario", nombre).stream()
                .map(f -> f.get(9).decimalValue().stripTrailingZeros().toPlainString() + " " + f.get(10).decimalValue().stripTrailingZeros().toPlainString()).toList());
        assertCifra(tarjeta(r, "Valor al costo").toString(), total(stock, "Todo el inventario", "Valor de compra"));
        assertCifra(tarjeta(r, "Valor a precio de venta").toString(), total(stock, "Todo el inventario", "Valor de venta"));
        assertTrue(filas(stock, "Por pedir", nombre).isEmpty());
        assertFila(stock, "Por pedir", poco.getProducto().getNombre(), "{\"Estado\":\"Bajo\",\"Stock\":7.5,\"Falta\":2.5}");
        assertFila(stock, "Por pedir", nada.getProducto().getNombre(), "{\"Estado\":\"Agotado\",\"Stock\":0}");
        assertEquals("Agotado", stock.at("/secciones/0/filas/0/0").asText());
        assertCifra(tarjeta(r, "Productos por reponer").toString(), tarjeta(stock, "Por pedir"));
        verificarArchivos("stock", "");
    }

    @Test
    void dosTamanosDelMismoProductoNoSeSuman() throws Exception {
        String nombre = unico(), rango = "?desde=2020-05-01&hasta=2020-05-31";
        for (String medida : List.of("250 ML", "500 ML")) {
            VarianteProducto v = producto(nombre, "5", "10", 1, "UNIDAD");
            v.getProducto().setMedida(medida);
            productos.save(v.getProducto());
            detalle(venta(LocalDateTime.of(2020, 5, 4, 10, 0), "10", Venta.EstadoVenta.PAGADO, null), v, null, "1", "0", "10", "5");
        }
        for (String medida : List.of("250 ML", "500 ML")) {
            assertFila(ver("ventas", rango), "Productos vendidos", nombre + " " + medida, "{\"Cantidad\":1,\"Ganancia\":5}");
            assertTrue(cuerpo("/api/reportes" + rango).contains(nombre + " " + medida + " (SUELTO)"));
        }
    }

    @Test
    void ventasCuadraConElReporteDeGanancias() throws Exception {
        String rango = "?desde=2021-03-01&hasta=2021-03-31";
        LocalDateTime dia = LocalDateTime.of(2021, 3, 31, 23, 59);
        VarianteProducto v = producto(unico(), "5", "10", 1, "UNIDAD");
        Servicio baño = new Servicio();
        baño.setNombre("Baño " + unico());
        servicios.save(baño);
        Cliente cliente = cliente("200", "25");

        // 3 a 10 (costaban 6) y un servicio de 15; devolvió 1
        Venta una = venta(dia, "35", Venta.EstadoVenta.PAGADO, null);
        DetalleVenta linea = detalle(una, v, null, "3", "1", "10", "6");
        detalle(una, null, baño, "1", "0", "15", null);
        pago(una, "20", PagoVenta.MetodoPago.EFECTIVO);
        pago(una, "25", PagoVenta.MetodoPago.YAPE);
        pago(una, "-10", PagoVenta.MetodoPago.EFECTIVO);
        Devolucion d = new Devolucion();
        d.setVenta(una);
        d.setDetalle(linea);
        d.setCantidad(BigDecimal.ONE);
        d.setMonto(BigDecimal.TEN);
        d.setMotivo("No le quedó");
        d.setFecha(dia.plusDays(2));
        d.setUsuario(vende);
        devoluciones.save(d);
        // Fiada y sin costo guardado: usa el actual, 5
        Venta fiada = venta(dia.minusDays(3), "40", Venta.EstadoVenta.PENDIENTE_PAGO, cliente);
        detalle(fiada, v, null, "4", "0", "10", null);
        pago(fiada, "15", PagoVenta.MetodoPago.PLIN);
        // Anulada: aparece, pero no suma
        Venta anulada = venta(dia.minusDays(5), "20", Venta.EstadoVenta.ANULADO, null);
        detalle(anulada, v, null, "2", "0", "10", "6");
        pago(anulada, "20", PagoVenta.MetodoPago.TRANSFERENCIA);
        venta(dia.plusMinutes(1), "99", Venta.EstadoVenta.PAGADO, null); // ya es abril

        JsonNode r = ver("ventas", rango);
        assertCifra("75", tarjeta(r, "Vendido"));
        assertCifra("43", tarjeta(r, "Ganancia")); // (20 - 12) + 15 + (40 - 20)
        assertCifra("2", tarjeta(r, "Ventas"));
        assertCifra("25", tarjeta(r, "Fiado por cobrar"));
        assertCifra("30", tarjeta(r, "Devuelto y anulado"));
        assertCifra("30", total(r, "Devoluciones y anulaciones", "Monto"));
        assertCifra("75", total(r, "Ventas", "Total"));
        assertCifra("10", total(r, "Ventas", "Efectivo"));
        assertCifra("0", total(r, "Ventas", "Transferencia"));
        assertCifra("50", total(r, "Ventas", "Pagado"));
        assertCifra("25", total(r, "Ventas", "Falta cobrar"));
        assertEquals(List.of("Anulada", "Por cobrar", "Pagada"), seccion(r, "Ventas").get("filas").valueStream().map(f -> f.get(11).asText()).toList());
        assertEquals(3, seccion(r, "Productos vendidos").get("filas").size());
        assertFila(r, "Productos vendidos", v.getProducto().getNombre(), "{\"Cantidad\":4,\"Costo\":20,\"Ganancia\":20,\"Margen\":0.5}");
        assertFila(r, "Productos vendidos", baño.getNombre(), "{\"Presentación\":null,\"Costo\":0,\"Ganancia\":15}");
        assertFila(r, "Por vendedor", "Vendedor", "{\"Ventas\":2,\"Vendido\":75,\"Ganancia\":43,\"Venta promedio\":37.5}");
        assertEquals(List.of("Anulación", "Devolución"), seccion(r, "Devoluciones y anulaciones").get("filas").valueStream().map(f -> f.get(2).asText()).toList());

        JsonNode resumen = mapper.readTree(cuerpo("/api/reportes" + rango)).get("resumen");
        assertCifra(resumen.get("ventas").asText(), total(r, "Productos vendidos", "Subtotal"));
        assertCifra(resumen.get("costo").asText(), total(r, "Productos vendidos", "Costo"));
        assertCifra(resumen.get("gananciaBruta").asText(), tarjeta(r, "Ganancia"));
        assertCifra(resumen.get("cantidadVentas").asText(), tarjeta(r, "Ventas"));
        verificarArchivos("ventas", rango);
    }

    @Test
    void ajustesSeparaLoPerdidoDelConteo() throws Exception {
        VarianteProducto v = producto(unico(), "5", "10", 1, "UNIDAD");
        LoteProducto l = lote(v, "10", null);
        LocalDateTime dia = LocalDateTime.of(2021, 4, 10, 9, 0);
        ajuste(l, "10", AjusteStock.Motivo.INGRESO, dia);
        ajuste(l, "-2", AjusteStock.Motivo.MERMA, dia);
        ajuste(l, "-1", AjusteStock.Motivo.VENCIDO, dia);
        ajuste(l, "-1.5", AjusteStock.Motivo.CONTEO, dia);
        ajuste(l, "1", AjusteStock.Motivo.CONTEO, dia);

        String rango = "?desde=2021-04-10&hasta=2021-04-10";
        JsonNode r = ver("ajustes", rango);
        assertCifra("15", tarjeta(r, "Perdido"));
        assertCifra("-2.5", tarjeta(r, "Diferencia por conteo"));
        assertCifra("5", tarjeta(r, "Ajustes"));
        assertFila(r, "Por motivo", "Conteo", "{\"Ajustes\":2,\"Valor al costo\":-2.5}");
        assertCifra("32.5", total(r, "Por motivo", "Valor al costo"));
        assertCifra("32.5", total(r, "Detalle", "Valor al costo"));
        verificarArchivos("ajustes", rango);
    }

    @Test
    void comprasNoCuentaElFleteComoDeuda() throws Exception {
        JsonNode antes = ver("compras", "?desde=2021-05-01&hasta=2021-05-31");
        VarianteProducto v = producto(unico(), "5", "10", 1, "UNIDAD");
        Compra debe = comprar(LocalDate.of(2021, 5, 1), v, "10", "5", "8", "20");
        comprar(LocalDate.of(2021, 5, 31), v, "2", "5", "0", "10");
        pagar(debe, "20", LocalDateTime.of(2021, 5, 31, 20, 0), null);
        pagar(debe, "7", LocalDateTime.of(2021, 5, 31, 20, 0), LocalDateTime.of(2021, 5, 31, 21, 0));

        String rango = "?desde=2021-05-01&hasta=2021-05-31";
        JsonNode r = ver("compras", rango);
        assertCifra("60", tarjeta(r, "Comprado"));
        assertCifra("8", tarjeta(r, "Fletes"));
        assertCifra("30", tarjeta(r, "Pagado"));
        assertCifra("30", tarjeta(r, "Deuda"));
        assertCifra("68", total(r, "Compras", "Total"));
        assertCifra("60", total(r, "Productos comprados", "Subtotal"));
        assertCifra("20", total(r, "Pagos a proveedores", "Monto"));
        BigDecimal deudaAntes = antes.at("/secciones/3/total").isNull() ? BigDecimal.ZERO : total(antes, "Deuda actual por proveedor", "Deuda");
        assertCifra("30", total(r, "Deuda actual por proveedor", "Deuda").subtract(deudaAntes));
        assertEquals("2021-05-01", filas(r, "Deuda actual por proveedor", proveedor.getNombreEmpresa()).getFirst().get(5).asText());
        verificarArchivos("compras", rango);
    }

    @Test
    void cajaExplicaDeDondeSaleLoQueDebiaHaber() throws Exception {
        LocalDateTime abre = LocalDateTime.of(2021, 6, 30, 8, 0);
        // Cobró 80 en efectivo, gastó 4.50 y pagó 15 a un proveedor; cerró al día siguiente con 2 menos
        ArqueoCaja c = caja(abre, abre.plusDays(1), "100", "160.50", "33", "15");
        c.setSaldoRealEfectivo(new BigDecimal("158.50"));
        c.setDiferencia(new BigDecimal("-2"));
        c.setJustificacionDiferencia("Vuelto mal dado");
        cajas.save(c);
        gasto("4.50", abre.plusHours(20));
        gasto("9", abre.plusDays(2)); // de otra caja

        String rango = "?desde=2021-06-01&hasta=2021-06-30";
        JsonNode r = ver("caja", rango);
        assertCifra("1", tarjeta(r, "Cierres"));
        assertCifra("2", tarjeta(r, "Faltantes"));
        assertCifra("0", tarjeta(r, "Sobrantes"));
        assertCifra("33", tarjeta(r, "Cobrado digital"));
        assertCifra("80", total(r, "Cajas", "Cobrado en efectivo"));
        assertCifra("4.5", total(r, "Cajas", "Gastos"));
        assertCifra("4.5", total(r, "Gastos", "Monto"));
        assertCifra("-2", total(r, "Cajas", "Diferencia"));
        verificarArchivos("caja", rango);
        // La caja abierta no tiene cierre ni conteo
        verificarArchivos("caja", "?desde=" + LocalDate.now().minusDays(1) + "&hasta=" + LocalDate.now());
    }

    @Test
    void clientesDiceQuienPasoSuLimiteYDesdeCuandoDebe() throws Exception {
        JsonNode antes = ver("clientes", null);
        Cliente cerca = cliente("100", "80"), pasado = cliente(null, "30"), bien = cliente("100", "79.99");
        LocalDateTime hace400 = LocalDate.now().minusDays(400).atTime(10, 0);
        Venta vieja = venta(hace400, "70", Venta.EstadoVenta.PENDIENTE_PAGO, cerca);
        pago(vieja, "20", PagoVenta.MetodoPago.EFECTIVO);
        venta(hace400.plusDays(5), "30", Venta.EstadoVenta.PENDIENTE_PAGO, cerca);

        JsonNode r = ver("clientes", null);
        assertSubio(antes, r, "Por cobrar", "189.99");
        assertSubio(antes, r, "Clientes con deuda", "3");
        assertSubio(antes, r, "Sobre su límite", "1");
        assertFila(r, "Clientes con deuda", cerca.getNombreCompleto(), "{\"Debe\":80,\"Disponible\":20,\"Ventas por cobrar\":2,\"Desde\":\"%s\",\"Días\":400,\"Estado\":\"Cerca del límite\"}"
                .formatted(hace400.toLocalDate()));
        assertFila(r, "Clientes con deuda", pasado.getNombreCompleto(), "{\"Límite\":0,\"Disponible\":0,\"Desde\":null,\"Estado\":\"Supera el límite\"}");
        assertFila(r, "Clientes con deuda", bien.getNombreCompleto(), "{\"Estado\":\"Dentro del límite\"}");
        List<JsonNode> suyas = filas(r, "Ventas por cobrar", cerca.getNombreCompleto());
        assertEquals(List.of("50.0", "30.0"), suyas.stream().map(f -> f.get(5).asText()).toList());
        assertTrue(tarjeta(r, "Deuda más antigua").intValue() >= 400);
        verificarArchivos("clientes", "");
    }

    // ---------- lo que vale para todos ----------

    @Test
    void todosSalenEnPantallaPdfYExcelConLasMismasCifras() throws Exception {
        String hoy = "?desde=" + LocalDate.now().minusYears(3) + "&hasta=" + LocalDate.now();
        for (String tipo : TIPOS) {
            for (String rango : List.of(hoy, "?desde=2019-01-01&hasta=2019-01-01")) verificarArchivos(tipo, rango);
        }
        JsonNode vacio = ver("ventas", "?desde=2019-01-01&hasta=2019-01-01");
        for (JsonNode s : vacio.get("secciones")) assertTrue(s.get("total").isNull() && s.get("filas").isEmpty() && !s.get("vacio").asText().isEmpty());
        assertTrue(ver("inventario", hoy).get("desde").isNull());
        assertTrue(ver("clientes", hoy).get("hasta").isNull());
    }

    @Test
    void soloElAdministradorYConDatosValidos() throws Exception {
        String hoy = LocalDate.now().toString(), rango = "?desde=" + hoy + "&hasta=" + hoy;
        for (String tipo : TIPOS) {
            for (String archivo : List.of("", "/pdf", "/excel")) pedir("/api/reportes/tablas/" + tipo + archivo + rango, vendedor).andExpect(status().isForbidden());
        }
        pedir("/api/reportes/tablas/otro" + rango, admin).andExpect(status().isBadRequest()).andExpect(content().string(containsString("no existe")));
        pedir("/api/reportes/tablas/ventas", admin).andExpect(status().isBadRequest()).andExpect(content().string(containsString("fechas")));
        pedir("/api/reportes/tablas/caja/pdf?desde=2021-01-02&hasta=2021-01-01", admin).andExpect(status().isBadRequest());
        pedir("/api/reportes/tablas/compras/excel?desde=2017-01-01&hasta=2021-01-01", admin).andExpect(status().isBadRequest());
        String manana = LocalDate.now().plusDays(1).toString();
        for (String ruta : List.of("", "/pdf", "/tablas/ventas", "/tablas/caja/excel")) {
            pedir("/api/reportes" + ruta + "?desde=" + hoy + "&hasta=" + manana, admin).andExpect(status().isBadRequest()).andExpect(content().string(containsString("futuras")));
        }
        pedir("/api/reportes/tablas/inventario/excel", admin).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("inventario_" + hoy + ".xlsx")));
        pedir("/api/reportes/tablas/compras/pdf?desde=2021-01-01&hasta=2021-01-31", admin)
                .andExpect(header().string("Content-Disposition", containsString("compras_2021-01-01_a_2021-01-31.pdf")));
    }

    /** El PDF sale, y en el Excel cada celda y cada fórmula dan lo mismo que la pantalla. */
    void verificarArchivos(String tipo, String rango) throws Exception {
        var estadisticas = fabrica.unwrap(SessionFactory.class).getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        JsonNode r = ver(tipo, rango);
        assertTrue(estadisticas.getPrepareStatementCount() < 20, tipo + " hace una consulta por fila: " + estadisticas.getPrepareStatementCount());
        estadisticas.setStatisticsEnabled(false);

        byte[] pdf = pedir("/api/reportes/tablas/" + tipo + "/pdf" + rango, admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        byte[] excel = pedir("/api/reportes/tablas/" + tipo + "/excel" + rango, admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            libro.getCreationHelper().createFormulaEvaluator().evaluateAll();
            assertEquals(r.get("secciones").size() + 1, libro.getNumberOfSheets());
            for (int i = 0; i < r.get("tarjetas").size(); i++) {
                assertEquals(r.at("/tarjetas/" + i + "/valor").asDouble(), libro.getSheet("Resumen").getRow(5).getCell(i).getNumericCellValue(), 0.001);
            }
            for (JsonNode s : r.get("secciones")) {
                XSSFSheet hoja = libro.getSheet(s.get("titulo").asText());
                int columnas = s.get("columnas").size(), fila = 5;
                for (JsonNode f : s.get("filas")) {
                    assertEquals(columnas, f.size(), s.get("titulo").asText());
                    for (int i = 0; i < columnas; i++) {
                        var celda = hoja.getRow(fila).getCell(i);
                        if (f.get(i).isNumber()) assertEquals(f.get(i).asDouble(), celda.getNumericCellValue(), 0.0001);
                        else if (s.at("/columnas/" + i + "/formato").asText().startsWith("FECHA") && !f.get(i).isNull()) assertEquals(f.get(i).asText().substring(0, 10), celda.getLocalDateTimeCellValue().toLocalDate().toString());
                        else assertEquals(f.get(i).isNull() ? CellType.BLANK : CellType.STRING, celda.getCellType());
                    }
                    fila++;
                }
                if (s.get("total").isNull()) continue;
                assertEquals(columnas, s.get("total").size());
                for (int i = 1; i < columnas; i++) {
                    JsonNode total = s.get("total").get(i);
                    if (total.isNull()) continue;
                    var celda = hoja.getRow(fila).getCell(i);
                    assertEquals(CellType.FORMULA, celda.getCellType());
                    assertEquals(total.asDouble(), celda.getNumericCellValue(), 0.001, tipo + ": " + s.at("/columnas/" + i + "/titulo"));
                }
            }
        }
    }

    // ---------- lectura ----------

    JsonNode ver(String tipo, String rango) throws Exception {
        return mapper.readTree(cuerpo("/api/reportes/tablas/" + tipo + (rango == null ? "" : rango)));
    }

    String cuerpo(String ruta) throws Exception {
        return pedir(ruta, admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    ResultActions pedir(String ruta, String token) throws Exception {
        return mvc.perform(get(ruta).header("Authorization", "Bearer " + token));
    }

    String entrar(String usuario, String clave) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreUsuario\":\"%s\",\"contrasena\":\"%s\"}".formatted(usuario, clave)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    static JsonNode seccion(JsonNode r, String titulo) {
        return r.get("secciones").valueStream().filter(s -> s.get("titulo").asText().equals(titulo)).findFirst().orElseThrow();
    }

    static BigDecimal tarjeta(JsonNode r, String titulo) {
        return r.get("tarjetas").valueStream().filter(t -> t.get("titulo").asText().equals(titulo)).findFirst().orElseThrow().get("valor").decimalValue();
    }

    static int columna(JsonNode seccion, String titulo) {
        int i = seccion.get("columnas").valueStream().map(c -> c.get("titulo").asText()).toList().indexOf(titulo);
        assertTrue(i >= 0, titulo);
        return i;
    }

    static BigDecimal total(JsonNode r, String titulo, String columna) {
        JsonNode s = seccion(r, titulo);
        return s.get("total").get(columna(s, columna)).decimalValue();
    }

    /** Las que tienen ese texto en alguna celda. */
    static List<JsonNode> filas(JsonNode r, String titulo, String texto) {
        List<JsonNode> filas = new ArrayList<>();
        for (JsonNode f : seccion(r, titulo).get("filas")) if (f.valueStream().anyMatch(c -> c.asText().equals(texto))) filas.add(f);
        return filas;
    }

    /** Compara, en la primera fila con ese texto, las columnas que se nombran. */
    void assertFila(JsonNode r, String titulo, String texto, String esperado) throws Exception {
        JsonNode s = seccion(r, titulo), fila = filas(r, titulo, texto).getFirst();
        mapper.readTree(esperado).properties().forEach(e -> {
            JsonNode real = fila.get(columna(s, e.getKey()));
            if (e.getValue().isNumber()) assertEquals(e.getValue().asDouble(), real.asDouble(), 0.0001, e.getKey());
            else assertEquals(e.getValue(), real, e.getKey());
        });
    }

    static void assertCifra(String esperada, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperada).compareTo(real), "esperaba " + esperada + " y salió " + real);
    }

    static void assertSubio(JsonNode antes, JsonNode despues, String tarjeta, String cuanto) {
        assertCifra(cuanto, tarjeta(despues, tarjeta).subtract(tarjeta(antes, tarjeta)));
    }

    // ---------- datos ----------

    static String unico() {
        return "R" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    VarianteProducto producto(String nombre, String costo, String precio, int minimo, String unidad) {
        Categoria c = new Categoria();
        c.setNombre(unico());
        Marca m = new Marca();
        m.setNombre(unico());
        UnidadMedida u = new UnidadMedida();
        u.setNombre(unico());
        u.setAbreviatura("U");
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setPrecioCompra(new BigDecimal(costo));
        p.setPrecioVenta(new BigDecimal(precio));
        p.setStockMinimo(minimo);
        p.setCategoria(categorias.save(c));
        p.setMarca(marcas.save(m));
        p.setUnidadMedida(unidades.save(u));
        VarianteProducto v = new VarianteProducto();
        v.setProducto(productos.save(p));
        v.setNombreVariante("SUELTO");
        v.setUnidadMedida(VarianteProducto.UnidadMedida.valueOf(unidad));
        v.setPrecioVentaPublico(new BigDecimal(precio));
        return variantes.save(v);
    }

    VarianteProducto presentacion(VarianteProducto suelta, String factor, String precio, String minimo) {
        VarianteProducto v = new VarianteProducto();
        v.setProducto(suelta.getProducto());
        v.setNombreVariante("SACO");
        v.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
        v.setPrecioVentaPublico(new BigDecimal(precio));
        v.setFactorConversion(new BigDecimal(factor));
        v.setStockMinimoAlerta(new BigDecimal(minimo));
        return variantes.save(v);
    }

    LoteProducto lote(VarianteProducto v, String stock, LocalDate vence) {
        LoteProducto l = new LoteProducto();
        l.setVariante(v);
        l.setStockActual(new BigDecimal(stock));
        l.setFechaVencimiento(vence);
        l.setFechaIngreso(LocalDate.now());
        return lotes.save(l);
    }

    void ajuste(LoteProducto l, String cantidad, AjusteStock.Motivo motivo, LocalDateTime fecha) {
        AjusteStock a = new AjusteStock();
        a.setLote(l);
        a.setCantidad(new BigDecimal(cantidad));
        a.setMotivo(motivo);
        a.setFecha(fecha);
        a.setUsuario(vende);
        ajustes.save(a);
    }

    Compra comprar(LocalDate fecha, VarianteProducto v, String cantidad, String costo, String flete, String pagado) {
        BigDecimal total = new BigDecimal(cantidad).multiply(new BigDecimal(costo)), pago = new BigDecimal(pagado);
        Compra c = new Compra();
        c.setProveedor(proveedor);
        c.setFechaCompra(fecha);
        c.setCostoTotalProductos(total);
        c.setCostoFlete(new BigDecimal(flete));
        c.setMontoPagado(pago);
        c.setEstadoPago(pago.compareTo(total) == 0 ? Compra.EstadoPagoCompra.PAGADO : pago.signum() == 0 ? Compra.EstadoPagoCompra.DEUDA : Compra.EstadoPagoCompra.PARCIAL);
        DetalleCompra d = new DetalleCompra();
        d.setCompra(compras.save(c));
        d.setVariante(v);
        d.setCantidadComprada(new BigDecimal(cantidad));
        d.setCantidadBonificacion(null);
        d.setCostoUnitario(new BigDecimal(costo));
        d.setSubtotal(total);
        detallesCompra.save(d);
        return c;
    }

    void pagar(Compra compra, String monto, LocalDateTime fecha, LocalDateTime anulado) {
        PagoProveedor p = new PagoProveedor();
        p.setCompra(compra);
        p.setMonto(new BigDecimal(monto));
        p.setFechaPago(fecha);
        p.setFechaAnulacion(anulado);
        p.setMetodoPago(PagoProveedor.MetodoPagoProveedor.BANCO);
        pagosProveedor.save(p);
    }

    Cliente cliente(String limite, String deuda) {
        Cliente c = new Cliente();
        c.setNombreCompleto("Cliente " + unico());
        c.setLimiteCredito(limite == null ? null : new BigDecimal(limite));
        c.setDeudaActual(new BigDecimal(deuda));
        return clientes.save(c);
    }

    Venta venta(LocalDateTime fecha, String total, Venta.EstadoVenta estado, Cliente cliente) {
        Venta v = new Venta();
        v.setUsuario(vende);
        v.setCliente(cliente);
        v.setFechaVenta(fecha);
        v.setTotalVenta(new BigDecimal(total));
        v.setEstado(estado);
        if (estado == Venta.EstadoVenta.ANULADO) {
            v.setAnuladaPor(vende);
            v.setFechaAnulacion(fecha.plusHours(1));
            v.setMotivoAnulacion("Anulada");
        }
        return ventas.save(v);
    }

    DetalleVenta detalle(Venta venta, VarianteProducto v, Servicio s, String cantidad, String devuelta, String precio, String costo) {
        DetalleVenta d = new DetalleVenta();
        d.setVenta(venta);
        d.setVariante(v);
        d.setServicio(s);
        d.setTipoItem(s == null ? DetalleVenta.TipoItem.PRODUCTO : DetalleVenta.TipoItem.SERVICIO);
        d.setCantidad(new BigDecimal(cantidad));
        d.setCantidadDevuelta(new BigDecimal(devuelta));
        d.setPrecioUnitarioVenta(new BigDecimal(precio));
        d.setCostoUnitario(costo == null ? null : new BigDecimal(costo));
        d.setSubtotal(d.restante().multiply(d.getPrecioUnitarioVenta()));
        return detalles.save(d);
    }

    void pago(Venta venta, String monto, PagoVenta.MetodoPago metodo) {
        PagoVenta p = new PagoVenta();
        p.setVenta(venta);
        p.setMonto(new BigDecimal(monto));
        p.setMetodoPago(metodo);
        p.setFechaPago(venta.getFechaVenta());
        pagos.save(p);
    }

    ArqueoCaja caja(LocalDateTime abre, LocalDateTime cierra, String inicial, String esperado, String digital, String proveedores) {
        ArqueoCaja c = new ArqueoCaja();
        c.setFechaApertura(abre);
        c.setFechaCierre(cierra);
        c.setSaldoInicialEfectivo(new BigDecimal(inicial));
        c.setSaldoEsperadoEfectivo(new BigDecimal(esperado));
        c.setSaldoEsperadoDigital(new BigDecimal(digital));
        c.setPagadoProveedores(proveedores == null ? null : new BigDecimal(proveedores));
        c.setEstado(cierra == null ? ArqueoCaja.EstadoCaja.ABIERTA : ArqueoCaja.EstadoCaja.CERRADA);
        return cajas.save(c);
    }

    void gasto(String monto, LocalDateTime fecha) throws Exception {
        Gasto g = mapper.readValue("{\"descripcion\":\"Pasaje\",\"monto\":" + monto + "}", Gasto.class);
        g.setUsuario(vende);
        gastos.save(g);
        g.setFecha(fecha); // al crearlo siempre pone la de hoy
        gastos.save(g);
    }
}
