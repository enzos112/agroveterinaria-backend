package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.jayway.jsonpath.JsonPath;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Pedido, confirmación, llegada y comparación con la boleta; y la variación del costo. */
@SpringBootTest
@AutoConfigureMockMvc
class OrdenesYBoletasTests {

    @Autowired MockMvc mvc;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired UnidadMedidaRepository unidades;
    @Autowired ProveedorRepository proveedores;
    @Autowired ProductoRepository productos;
    @Autowired VarianteProductoRepository variantes;
    @Autowired CompraRepository compras;
    @Autowired OrdenCompraRepository ordenes;
    @Autowired ArqueoCajaRepository cajas;

    String admin;
    long proveedor, cerdos, shampoo, urea;

    @BeforeEach
    void preparar() throws Exception {
        admin = JsonPath.read(leer(pedir(HttpMethod.POST, "/api/auth/login", "{\"nombreUsuario\":\"admin\",\"contrasena\":\"clave-de-prueba\"}")), "$.token");
        proveedor = nuevoProveedor();
        cerdos = producto("ENGORDE CERDOS");
        shampoo = producto("SHAMPOO ANTIPULGAS 250 ML");
        urea = producto("UREA AGRICOLA");
    }

    @Test
    void delPedidoALaComparacionConLaBoleta() throws Exception {
        long orden = crear(linea(cerdos, "10") + "," + linea(shampoo, "4") + "," + linea(urea, "2"));
        String ruta = "/api/ordenes/" + orden;
        assertTrue(texto(ruta + "/pdf").matches("(?s).*Cotización N.º " + orden + ".*ENGORDE CERDOS.*10.*UREA AGRICOLA.*"));

        // Sin confirmar no se puede recibir
        comprar(orden, proveedor, "[]").andExpect(status().isBadRequest());
        comprar(orden, proveedor, detalle(cerdos, "8", "90")).andExpect(status().isBadRequest()).andExpect(content().string(containsString("cotización")));
        pedir(HttpMethod.GET, "/api/ordenes?cotizacion=true&size=1", null).andExpect(jsonPath("$.content[0].id").value(orden)).andExpect(jsonPath("$.content[0].total").value(nullValue()));

        pedir(HttpMethod.POST, ruta + "/confirmar", "{\"detalles\":[" + precio(cerdos, "10", "90") + "]}").andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, ruta + "/confirmar", "{\"detalles\":[" + linea(cerdos, "9") + "," + precio(shampoo, "4", "12.5") + "," + linea(urea, "0") + "]}")
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("precio")));
        pedir(HttpMethod.POST, ruta + "/confirmar", "{\"detalles\":[" + linea(cerdos, "0") + "," + linea(shampoo, "0") + "," + linea(urea, "0") + "]}").andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, ruta + "/confirmar", "{\"detalles\":[" + precio(cerdos, "9", "90") + "," + precio(shampoo, "4", "12.5") + "," + linea(urea, "0") + "]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.detalles[1].subtotal").value(50.0)).andExpect(jsonPath("$.total").value(860.0)).andExpect(jsonPath("$.estado").value("CONFIRMADA")).andExpect(jsonPath("$.detalles[0].cantidadConfirmada").value(9));
        String hoja = texto(ruta + "/pdf");
        assertFalse(hoja.contains("UREA")); // no tiene: ya no se pide
        assertTrue(hoja.contains("Orden de compra N.º " + orden) && hoja.contains("S/ 12.50") && hoja.contains("S/ 860.00"), hoja);
        pedir(HttpMethod.GET, "/api/ordenes?cotizacion=false&size=1", null).andExpect(jsonPath("$.content[0].id").value(orden));
        pedir(HttpMethod.GET, "/api/ordenes?cotizacion=true&size=200", null).andExpect(jsonPath("$.content[*].id", not(hasItem((int) orden))));

        comprar(orden, nuevoProveedor(), detalle(cerdos, "8", "90")).andExpect(status().isBadRequest()).andExpect(content().string(containsString("otro proveedor")));
        assertEquals(OrdenCompra.Estado.CONFIRMADA, ordenes.findById(orden).orElseThrow().getEstado());
        long compra = numero(leer(comprar(orden, proveedor, detalle(cerdos, "8", "90") + "," + detalle(shampoo, "4", "12.5"))), "$.id");
        pedir(HttpMethod.GET, ruta, null).andExpect(jsonPath("$.estado").value("RECIBIDA")).andExpect(jsonPath("$.compraId").value(compra));
        comprar(orden, proveedor, detalle(cerdos, "1", "90")).andExpect(status().isBadRequest());
        pedir(HttpMethod.POST, ruta + "/anular", null).andExpect(status().isBadRequest());

        // Sin boleta se compara con lo confirmado
        pedir(HttpMethod.GET, "/api/compras/" + compra, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.comparacion[*].estado", contains("Faltó", "Coincide", "No lo mandó"))).andExpect(jsonPath("$.comparacion[0].diferencia").value(1));

        // La boleta cobra 9 de engorde, el shampoo y algo que nadie registró
        subir(compra, boleta()).andExpect(status().isOk()).andExpect(jsonPath("$.lineas", hasSize(3)))
                .andExpect(jsonPath("$.lineas[0].varianteId").value(cerdos)).andExpect(jsonPath("$.lineas[1].varianteId").value(shampoo))
                .andExpect(jsonPath("$.lineas[2].varianteId").value(nullValue())).andExpect(jsonPath("$.compra.boletaRevisada").value(nullValue()))
                .andExpect(jsonPath("$.comparacion[*].estado", contains("Faltó", "Coincide", "No lo mandó", "Faltó")))
                .andExpect(jsonPath("$.comparacion[0].precioDistinto").value(false)).andExpect(jsonPath("$.porReclamar").value(130.0)); // 90 + 2 × 20
        assertArrayEquals(boletaGuardada, mvc.perform(request(HttpMethod.GET, "/api/compras/" + compra + "/boleta").header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsByteArray());

        // La persona dice que el tercero es la urea: queda recordado para la próxima boleta de ese proveedor
        guardar(compra, "{\"texto\":\"ENG. CERDO X 40KG\",\"cantidad\":9,\"precio\":90,\"varianteId\":%d},{\"texto\":\"ABONO N46\",\"cantidad\":2,\"precio\":20,\"varianteId\":%d}".formatted(cerdos, urea))
                .andExpect(status().isOk()).andExpect(jsonPath("$.compra.boletaRevisada").value(notNullValue()))
                .andExpect(jsonPath("$.comparacion[*].estado", contains("Faltó", "No está en la boleta", "Faltó")));
        long otra = numero(leer(comprar(null, proveedor, detalle(shampoo, "4", "12.5"))), "$.id");
        subir(otra, boleta()).andExpect(jsonPath("$.lineas[2].varianteId").value(urea)).andExpect(jsonPath("$.lineas[0].varianteId").value(cerdos));

        String revision = texto("/api/compras/" + compra + "/pdf");
        assertTrue(revision.contains("Por reclamar") && revision.contains("UREA AGRICOLA") && revision.contains("Orden de compra N.º " + orden), revision);
    }

    @Test
    void soloSeAceptanArchivosYCantidadesValidas() throws Exception {
        long compra = numero(leer(comprar(null, proveedor, detalle(cerdos, "8", "90"))), "$.id");
        pedir(HttpMethod.GET, "/api/compras/" + compra, null).andExpect(jsonPath("$.comparacion[0].estado").value(nullValue()));
        subir(compra, "hola mundo".getBytes()).andExpect(status().isBadRequest()).andExpect(content().string(containsString("no es un PDF")));
        subir(compra, "%PDF-1.7 roto".getBytes()).andExpect(status().isBadRequest()).andExpect(content().string(containsString("No se pudo abrir")));
        mvc.perform(multipart("/api/compras/" + compra + "/boleta").header("Authorization", "Bearer " + admin)).andExpect(status().isBadRequest());
        pedir(HttpMethod.GET, "/api/compras/" + compra + "/boleta", null).andExpect(status().isNotFound());
        guardar(compra, "{\"texto\":\"X\",\"cantidad\":0}").andExpect(status().isBadRequest());
        guardar(compra, "null").andExpect(status().isBadRequest());
        // 10 comprados y 2 de regalo coinciden con una boleta de 10 o de 12
        long conRegalo = numero(leer(comprar(null, proveedor, detalle(cerdos, "10", "90").replace("}", ",\"bonificacion\":2}"))), "$.id");
        for (var caso : List.of(List.of("10", "Coincide"), List.of("12", "Coincide"), List.of("13", "Faltó"), List.of("9", "Llegó de más"))) {
            guardar(conRegalo, "{\"texto\":\"X\",\"cantidad\":%s,\"varianteId\":%d}".formatted(caso.getFirst(), cerdos)).andExpect(jsonPath("$.comparacion[0].estado").value(caso.getLast()));
        }

        for (String malos : List.of("", linea(cerdos, "0"), linea(cerdos, "-1"), linea(cerdos, "1.234"), linea(cerdos, "1") + "," + linea(cerdos, "2"), "null")) {
            pedir(HttpMethod.POST, "/api/ordenes", cuerpo(malos)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void unaOrdenConfirmadaQueSeModificaVuelveAQuedarPendiente() throws Exception {
        long orden = crear(linea(cerdos, "10"));
        pedir(HttpMethod.POST, "/api/ordenes/" + orden + "/confirmar", "{\"detalles\":[" + precio(cerdos, "8", "90") + "]}").andExpect(status().isOk());
        pedir(HttpMethod.PUT, "/api/ordenes/" + orden, cuerpo(linea(cerdos, "5") + "," + linea(urea, "1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE")).andExpect(jsonPath("$.detalles[*].cantidad", contains(5, 1)))
                .andExpect(jsonPath("$.detalles[0].cantidadConfirmada").value(nullValue())).andExpect(jsonPath("$.fechaConfirmacion").value(nullValue()))
                .andExpect(jsonPath("$.total").value(nullValue()));
        pedir(HttpMethod.GET, "/api/ordenes?estado=PENDIENTE&size=1", null).andExpect(jsonPath("$.content[0].id").value(orden)).andExpect(jsonPath("$.content[0].detalles", hasSize(2)));
        pedir(HttpMethod.POST, "/api/ordenes/" + orden + "/anular", null).andExpect(jsonPath("$.estado").value("ANULADA"));
        pedir(HttpMethod.PUT, "/api/ordenes/" + orden, cuerpo(linea(cerdos, "5"))).andExpect(status().isBadRequest());
        assertTrue(texto("/api/ordenes/" + orden + "/pdf").contains("ANULADA"));
    }

    @Test
    void elCostoPromedioPesaLaCantidadYSeparaProveedores() throws Exception {
        long otro = nuevoProveedor();
        LocalDate mes = LocalDate.now().withDayOfMonth(1), pasado = mes.minusMonths(1);
        comprar(null, proveedor, detalle(cerdos, "100", "90"), pasado).andExpect(status().isOk());
        comprar(null, otro, detalle(cerdos, "2", "100"), pasado).andExpect(status().isOk());
        comprar(null, otro, detalle(cerdos, "10", "99"), mes).andExpect(status().isOk());
        comprar(null, otro, detalle(cerdos, "1", "50"), mes.minusMonths(4)).andExpect(status().isOk()); // fuera de los 3 meses

        String ruta = "/api/reportes/precios", quien = "?meses=3&varianteId=" + cerdos;
        pedir(HttpMethod.GET, ruta + quien, null).andExpect(status().isOk()).andExpect(jsonPath("$.meses", hasSize(3)))
                .andExpect(jsonPath("$.meses[0].promedio").value(nullValue())).andExpect(jsonPath("$.meses[1].promedio").value(90.20)).andExpect(jsonPath("$.meses[2].promedio").value(99.0))
                .andExpect(jsonPath("$.meses[1].porProveedor['" + proveedor + "']").value(90.0)).andExpect(jsonPath("$.meses[1].porProveedor['" + otro + "']").value(100.0))
                .andExpect(jsonPath("$.proveedores", hasSize(2))).andExpect(jsonPath("$.tabla.secciones[0].filas", hasSize(2))).andExpect(jsonPath("$.tabla.tarjetas[1].titulo").value("Subió"));
        pedir(HttpMethod.GET, ruta + quien + "&proveedorId=" + proveedor, null).andExpect(jsonPath("$.meses[1].promedio").value(90.0)).andExpect(jsonPath("$.meses[2].promedio").value(nullValue()));
        pedir(HttpMethod.GET, ruta + "?varianteId=" + urea, null).andExpect(status().isOk()).andExpect(jsonPath("$.tabla.tarjetas", hasSize(2)));
        pedir(HttpMethod.GET, ruta + "?meses=0&varianteId=" + urea, null).andExpect(status().isBadRequest());
        for (String de : List.of(quien, "?varianteId=" + urea)) for (String archivo : List.of("/pdf", "/excel")) {
            assertTrue(pedir(HttpMethod.GET, ruta + archivo + de, null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray().length > 1000);
        }
        String vendido = leer(pedir(HttpMethod.GET, "/api/compras/vendido-por-proveedor", null));
        assertEquals(List.of((int) cerdos), JsonPath.read(vendido, "$[?(@.proveedorId==" + otro + ")].varianteId"));
    }

    @Test
    void elPagoDeLaOrdenPasaALaCompraYSaleUnaSolaVezDeLaCaja() throws Exception {
        boolean mia = cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).isEmpty();
        if (mia) leer(pedir(HttpMethod.POST, "/api/arqueos/abrir", "{\"saldoInicialEfectivo\":2000}"));
        try {
            BigDecimal antes = efectivo();
            long orden = crear(linea(cerdos, "10"));
            String ruta = "/api/ordenes/" + orden, caja = "{\"monto\":%s,\"metodoPago\":\"EFECTIVO_CAJA\"}";
            pedir(HttpMethod.POST, ruta + "/pago", caja.formatted("9")).andExpect(status().isBadRequest()); // aún es cotización
            leer(pedir(HttpMethod.POST, ruta + "/confirmar", "{\"detalles\":[" + precio(cerdos, "10", "9") + "]}"));
            pedir(HttpMethod.POST, ruta + "/pago", caja.formatted("90.1")).andExpect(status().isBadRequest()).andExpect(content().string(containsString("90.00")));
            pedir(HttpMethod.POST, ruta + "/pago", "{\"monto\":1,\"metodoPago\":\"BANCO\",\"fecha\":\"" + LocalDate.now().plusDays(1) + "\"}").andExpect(status().isBadRequest());
            pedir(HttpMethod.POST, ruta + "/pago", caja.formatted("90")).andExpect(status().isOk()).andExpect(jsonPath("$.pago.monto").value(90));
            pedir(HttpMethod.POST, ruta + "/pago", caja.formatted("1")).andExpect(status().isBadRequest());
            pedir(HttpMethod.POST, ruta + "/anular", null).andExpect(status().isBadRequest()).andExpect(content().string(containsString("pago")));
            cuadra(antes, "90");
            pedir(HttpMethod.POST, ruta + "/pago/anular", null).andExpect(status().isOk()).andExpect(jsonPath("$.pago").value(nullValue()));
            cuadra(antes, "0");
            leer(pedir(HttpMethod.POST, ruta + "/pago", caja.formatted("90")));

            // Llegan 8 de 10: ya se pagó de más y queda a favor
            long compra = numero(leer(comprar(orden, proveedor, detalle(cerdos, "8", "9"))), "$.id");
            cuadra(antes, "90");
            Compra llegada = compras.findById(compra).orElseThrow();
            assertEquals(Compra.EstadoPagoCompra.PAGADO, llegada.getEstadoPago());
            assertEquals(0, llegada.deuda().compareTo(new BigDecimal("-18")));
            String pagos = leer(pedir(HttpMethod.GET, "/api/compras/" + compra + "/pagos", null).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].monto").value(90)));
            pedir(HttpMethod.POST, "/api/compras/" + compra + "/pagos/" + numero(pagos, "$[0].id") + "/anular", null).andExpect(status().isOk()).andExpect(jsonPath("$.estadoPago").value("DEUDA"));
            cuadra(antes, "0");
        } finally {
            if (mia) cajas.delete(cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).orElseThrow()); // las demás pruebas abren la suya
        }
    }

    @Test
    void unSoloPagoCubreLasDeudasDelProveedorDesdeLaMasAntigua() throws Exception {
        long nueva = numero(leer(comprar(null, proveedor, detalle(cerdos, "1", "50"))), "$.id");
        long vieja = numero(leer(comprar(null, proveedor, detalle(cerdos, "1", "30"), LocalDate.now().minusDays(9))), "$.id");
        long ajena = numero(leer(comprar(null, nuevoProveedor(), detalle(cerdos, "1", "30"))), "$.id");
        String ruta = "/api/compras/deudas/" + proveedor + "/pagos", pago = "{\"monto\":%s,\"metodoPago\":\"BANCO\"}";
        pedir(HttpMethod.POST, ruta, pago.formatted("80.1")).andExpect(status().isBadRequest()).andExpect(content().string(containsString("80.00")));
        assertEquals(List.of("30", "50"), deudas(vieja, nueva)); // no se pagó a medias
        leer(pedir(HttpMethod.POST, ruta, pago.formatted("40")));
        assertEquals(List.of("0", "40"), deudas(vieja, nueva));
        leer(pedir(HttpMethod.POST, ruta, pago.formatted("40")));
        assertEquals(List.of("0", "0", "30"), deudas(vieja, nueva, ajena));
    }

    @Test
    void unProveedorPuedeNoTenerRucNiCelular() throws Exception {
        for (int i = 0; i < 2; i++) {
            pedir(HttpMethod.POST, "/api/proveedores", "{\"nombreEmpresa\":\"SIN DATOS\",\"ruc\":null,\"telefono\":null}").andExpect(status().isOk()).andExpect(jsonPath("$.ruc").value(nullValue()));
        }
        long id = numero(leer(pedir(HttpMethod.POST, "/api/proveedores", "{\"nombreEmpresa\":\"SIN DATOS\"}")), "$.id");
        pedir(HttpMethod.PUT, "/api/proveedores/" + id, "{\"nombreEmpresa\":\"SIN DATOS 2\"}").andExpect(status().isOk());
        pedir(HttpMethod.POST, "/api/proveedores", "{\"nombreEmpresa\":\"X\",\"ruc\":\"123\"}").andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void elVendedorNoEntraALasOrdenes() throws Exception {
        for (String ruta : List.of("/api/ordenes", "/api/compras/1", "/api/reportes/precios?varianteId=1")) mvc.perform(request(HttpMethod.GET, ruta)).andExpect(status().isForbidden());
    }

    // ---------- ayudas ----------

    List<String> deudas(long... ids) {
        return Arrays.stream(ids).mapToObj(id -> compras.findById(id).orElseThrow().deuda().stripTrailingZeros().toPlainString()).toList();
    }

    BigDecimal efectivo() {
        return cajas.findByEstado(ArqueoCaja.EstadoCaja.ABIERTA).orElseThrow().getSaldoEsperadoEfectivo();
    }

    void cuadra(BigDecimal antes, String salio) {
        assertEquals(0, antes.subtract(efectivo()).compareTo(new BigDecimal(salio)));
    }

    byte[] boletaGuardada;

    /** Como la imprime un facturador: los precios van sin IGV aparte y con renglones de totales. */
    byte[] boleta() {
        var salida = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, salida);
        doc.open();
        doc.add(new Paragraph("DISTRIBUIDORA DEL NORTE S.A.C.   RUC 20123456789\nBOLETA DE VENTA ELECTRONICA B001-000123\nFecha de emisión: 27/12/2026"));
        PdfPTable t = new PdfPTable(new float[]{1, 2, 2, 6, 2, 2, 2});
        for (String c : List.of("Item", "Cant.", "Unid.", "Descripción", "V.Unit", "P.Unit", "Importe",
                "1", "9.00", "NIU", "ENG. CERDO X 40KG", "76.27", "90.00", "810.00",
                "2", "4.00", "NIU", "SHAMPOO ANTIPULG. 250ML", "10.59", "12.50", "50.00",
                "3", "2.00", "NIU", "ABONO N46", "16.95", "20.00", "40.00")) t.addCell(c);
        doc.add(t);
        doc.add(new Paragraph("Op. gravada S/ 762.71\nI.G.V. 18% S/ 137.29\nImporte total S/ 900.00"));
        doc.close();
        return boletaGuardada = salida.toByteArray();
    }

    ResultActions subir(long compra, byte[] pdf) throws Exception {
        return mvc.perform(multipart("/api/compras/" + compra + "/boleta").file(new MockMultipartFile("archivo", "boleta.pdf", "application/pdf", pdf)).header("Authorization", "Bearer " + admin));
    }

    ResultActions guardar(long compra, String lineas) throws Exception {
        return pedir(HttpMethod.PUT, "/api/compras/" + compra + "/boleta/lineas", "{\"lineas\":[" + lineas + "]}");
    }

    String texto(String ruta) throws Exception {
        try (var pdf = Loader.loadPDF(pedir(HttpMethod.GET, ruta, null).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return new PDFTextStripper().getText(pdf);
        }
    }

    String linea(long variante, String cantidad) {
        return "{\"varianteId\":%d,\"cantidad\":%s}".formatted(variante, cantidad);
    }

    String precio(long variante, String cantidad, String costo) {
        return detalle(variante, cantidad, costo);
    }

    String cuerpo(String lineas) {
        return "{\"proveedorId\":%d,\"nota\":\" \",\"detalles\":[%s]}".formatted(proveedor, lineas);
    }

    long crear(String lineas) throws Exception {
        return numero(leer(pedir(HttpMethod.POST, "/api/ordenes", cuerpo(lineas))), "$.id");
    }

    String detalle(long variante, String cantidad, String costo) {
        return "{\"varianteId\":%d,\"cantidad\":%s,\"costoUnitario\":%s}".formatted(variante, cantidad, costo);
    }

    ResultActions comprar(Long orden, long deQuien, String detalles) throws Exception {
        return comprar(orden, deQuien, detalles, LocalDate.now());
    }

    ResultActions comprar(Long orden, long deQuien, String detalles, LocalDate fecha) throws Exception {
        return pedir(HttpMethod.POST, "/api/compras", "{\"ordenId\":%d,\"proveedorId\":%d,\"fechaCompra\":\"%s\",\"detalles\":[%s]}".formatted(orden, deQuien, fecha, detalles.equals("[]") ? "" : detalles));
    }

    long nuevoProveedor() {
        Proveedor p = new Proveedor();
        p.setNombreEmpresa("P" + UUID.randomUUID().toString().substring(0, 8));
        return proveedores.save(p).getId();
    }

    long producto(String nombre) {
        Categoria c = new Categoria();
        c.setNombre("C" + UUID.randomUUID().toString().substring(0, 8));
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setTieneVencimiento(false);
        p.setCategoria(categorias.save(c));
        Marca m = new Marca();
        m.setNombre(c.getNombre());
        p.setMarca(marcas.save(m));
        UnidadMedida u = new UnidadMedida();
        u.setNombre(c.getNombre());
        u.setAbreviatura(c.getNombre().substring(1, 6));
        p.setUnidadMedida(unidades.save(u));
        p.setProveedor(proveedores.findById(proveedor).orElseThrow());
        p.setPrecioCompra(new BigDecimal("5"));
        p.setPrecioVenta(new BigDecimal("500"));
        VarianteProducto v = new VarianteProducto();
        v.setProducto(productos.save(p));
        v.setNombreVariante("SACO");
        v.setUnidadMedida(VarianteProducto.UnidadMedida.UNIDAD);
        v.setPrecioVentaPublico(new BigDecimal("500"));
        return variantes.save(v).getId();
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

    long numero(String json, String ruta) {
        return ((Number) JsonPath.read(json, ruta)).longValue();
    }
}
