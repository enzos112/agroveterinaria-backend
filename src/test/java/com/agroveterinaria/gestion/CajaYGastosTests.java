package com.agroveterinaria.gestion;

import com.agroveterinaria.gestion.exception.GlobalExceptionHandler;
import com.agroveterinaria.gestion.model.*;
import com.agroveterinaria.gestion.repository.*;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.RollbackException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CajaYGastosTests {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired ArqueoCajaRepository cajas;
    @Autowired GastoRepository gastos;
    @Autowired CategoriaRepository categorias;
    @Autowired MarcaRepository marcas;
    @Autowired UnidadMedidaRepository unidades;
    @Autowired ProductoRepository productos;
    @Autowired LoteProductoRepository lotes;
    @Autowired VarianteProductoRepository variantes;
    @Autowired ClienteRepository clientes;
    @Autowired ServicioRepository servicios;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transacciones;

    String admin, cajero;
    Long cajaDeOtrasPruebas;

    /** La base se comparte con las otras clases: su caja se aparta y al final se vuelve a abrir igual. */
    @BeforeEach
    void preparar() throws Exception {
        if (usuarios.findByNombreUsuario("cajero").isEmpty()) {
            Usuario u = new Usuario();
            u.setNombreUsuario("cajero");
            u.setContrasena(encoder.encode("clave"));
            u.setNombreCompleto("Cajero");
            u.setRol(Usuario.Rol.VENDEDOR);
            usuarios.save(u);
        }
        cajaDeOtrasPruebas = abiertas().stream().map(ArqueoCaja::getId).findFirst().orElse(null);
        cerrarTodas();
        admin = entrar("admin", "clave-de-prueba");
        cajero = entrar("cajero", "clave");
    }

    @AfterEach
    void reponer() {
        cerrarTodas();
        if (cajaDeOtrasPruebas == null) return;
        ArqueoCaja caja = cajas.findById(cajaDeOtrasPruebas).orElseThrow();
        caja.setEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        cajas.save(caja);
    }

    // ---------- caja ----------

    @Test
    void unDiaCompletoDeCajaCuadra() throws Exception {
        long collar = producto("UNIDAD", "20");
        abrir("100").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ABIERTA"))
                .andExpect(jsonPath("$.abierta").doesNotExist());
        vender(collar, "2", "EFECTIVO").andExpect(status().isOk());
        vender(collar, "3", "YAPE").andExpect(status().isOk());
        gastar("15.50").andExpect(status().isOk());
        assertCaja("104.50", "30");

        cerrar("100", null).andExpect(status().isBadRequest()).andExpect(mensaje("motivo"));
        cerrar("100", "\"  \"").andExpect(status().isBadRequest());
        assertCaja("104.50", "30"); // sigue abierta

        ArqueoCaja cerrada = cajas.findById(id(cerrar("100", "\"Di mal un vuelto\"").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CERRADA")))).orElseThrow();
        assertMonto("-4.50", cerrada.getDiferencia());
        assertMonto("104.50", cerrada.getSaldoEsperadoEfectivo());
        assertEquals("Di mal un vuelto", cerrada.getJustificacionDiferencia());

        vender(collar, "1", "EFECTIVO").andExpect(status().isBadRequest()).andExpect(mensaje("caja está cerrada"));
        gastar("1").andExpect(status().isBadRequest()).andExpect(mensaje("caja"));
        cerrar("100", null).andExpect(status().isBadRequest()).andExpect(mensaje("No hay una caja abierta"));

        // Al día siguiente, sin diferencia no se pide motivo
        abrir("100").andExpect(status().isOk());
        vender(collar, "1", "EFECTIVO").andExpect(status().isOk());
        assertMonto("0", cajas.findById(id(cerrar("110.00", null).andExpect(status().isOk()))).orElseThrow().getDiferencia());
    }

    @Test
    void losMontosDeLaCajaSeValidan() throws Exception {
        for (String monto : List.of("null", "-1", "10.555", "\"mucho\"")) {
            abrir(monto).andExpect(status().isBadRequest());
        }
        assertTrue(abiertas().isEmpty());
        abrir("0").andExpect(status().isOk());
        for (String monto : List.of("null", "-1", "10.555")) {
            cerrar(monto, "\"x\"").andExpect(status().isBadRequest());
        }
        assertEquals(1, abiertas().size());
    }

    @Test
    void abrirNoPisaUnaCajaAnterior() throws Exception {
        long anterior = id(abrir("50").andExpect(status().isOk()));
        cerrar("50", null).andExpect(status().isOk());
        long nueva = id(pedir(HttpMethod.POST, "/api/arqueos/abrir", cajero,
                "{\"id\":%d,\"saldoInicialEfectivo\":80,\"justificacionDiferencia\":\"x\"}".formatted(anterior)).andExpect(status().isOk()));
        assertNotEquals(anterior, nueva);
        assertMonto("50", cajas.findById(anterior).orElseThrow().getSaldoInicialEfectivo());
    }

    @Test
    void noSeAbreUnaSegundaCaja() throws Exception {
        abrir("100").andExpect(status().isOk());
        abrir("50").andExpect(status().isBadRequest()).andExpect(mensaje("Ya existe una caja abierta"));
        assertThrows(DataIntegrityViolationException.class, () -> cajas.saveAndFlush(cajaAbierta()));
        assertCaja("100", "0");
    }

    @Test
    void dosAperturasALaVezDejanUnaSola() throws Exception {
        // La primera se guarda pero aún no confirma: la segunda no la ve y pasa la primera revisión
        CompletableFuture<ResultActions> segunda = new TransactionTemplate(transacciones).execute(t -> {
            cajas.saveAndFlush(cajaAbierta());
            var pedido = CompletableFuture.supplyAsync(() -> {
                try {
                    return abrir("50");
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            esperar(500);
            return pedido;
        });
        segunda.get().andExpect(status().isBadRequest()).andExpect(mensaje("Ya existe una caja abierta"));
        assertEquals(1, abiertas().size());
        pedir(HttpMethod.GET, "/api/arqueos/estado", cajero, null).andExpect(status().isOk());
    }

    @Test
    void unaCajaAbiertaDesdeAntesQuedaMarcadaAlUsarse() throws Exception {
        abrir("100").andExpect(status().isOk());
        jdbc.update("update arqueos_caja set abierta = null");
        gastar("1").andExpect(status().isOk());
        assertThrows(DataIntegrityViolationException.class, () -> cajas.saveAndFlush(cajaAbierta()));
    }

    // ---------- gastos ----------

    @Test
    void unGastoInvalidoNoTocaLaCaja() throws Exception {
        abrir("100").andExpect(status().isOk());
        long antes = gastos.count();
        for (String monto : List.of("-500", "0", "null", "1.555")) {
            gastar(monto).andExpect(status().isBadRequest());
        }
        gastar("-500").andExpect(jsonPath("$.detail").value("El monto debe ser mayor a 0."));
        gastar("100.01").andExpect(status().isBadRequest()).andExpect(mensaje("Saldo insuficiente"));
        for (String descripcion : List.of(" ", "x".repeat(256))) {
            pedir(HttpMethod.POST, "/api/gastos", cajero, "{\"descripcion\":\"%s\",\"monto\":5}".formatted(descripcion)).andExpect(status().isBadRequest());
        }
        assertEquals(antes, gastos.count());
        assertCaja("100", "0");
        gastar("100").andExpect(status().isOk());
        assertCaja("0", "0");
    }

    @Test
    void mandarUnIdNoPisaOtroGasto() throws Exception {
        abrir("100").andExpect(status().isOk());
        long primero = id(gastar("10.25").andExpect(status().isOk()).andExpect(jsonPath("$.monto").value(10.25))
                .andExpect(jsonPath("$.categoria").value("OTROS")).andExpect(jsonPath("$.usuario.nombreUsuario").value("cajero")));
        long segundo = id(pedir(HttpMethod.POST, "/api/gastos", cajero,
                "{\"id\":%d,\"descripcion\":\"Otro\",\"monto\":1,\"categoria\":\"INSUMOS\"}".formatted(primero)).andExpect(status().isOk()));
        assertNotEquals(primero, segundo);
        Gasto intacto = gastos.findById(primero).orElseThrow();
        assertEquals("Pasaje", intacto.getDescripcion());
        assertNotNull(intacto.getFecha());
        assertCaja("88.75", "0");
    }

    @Test
    void elResumenDelDiaSumaLosGastos() throws Exception {
        abrir("100").andExpect(status().isOk());
        BigDecimal antes = gastosDeHoy();
        gastar("0.10").andExpect(status().isOk());
        gastar("0.20").andExpect(status().isOk());
        assertMonto("0.30", gastosDeHoy().subtract(antes));
    }

    // ---------- errores ----------

    @Test
    void cadaErrorLlegaConSuCodigoYSinDetalleTecnico() throws Exception {
        sinDetalle(pedir(HttpMethod.GET, "/api/no-hay-nada", cajero, null).andExpect(status().isNotFound()));
        sinDetalle(pedir(HttpMethod.DELETE, "/api/gastos", cajero, null).andExpect(status().isMethodNotAllowed()));
        sinDetalle(pedir(HttpMethod.POST, "/api/gastos", cajero, "{\"monto\":").andExpect(status().isBadRequest()));
        sinDetalle(pedir(HttpMethod.POST, "/api/gastos", cajero, "{\"descripcion\":\"a\",\"monto\":1,\"categoria\":\"NADA\"}").andExpect(status().isBadRequest()));
        sinDetalle(pedir(HttpMethod.PUT, "/api/clientes/abc", admin, "{\"nombreCompleto\":\"Rosa\"}").andExpect(status().isBadRequest()));
        sinDetalle(pedir(HttpMethod.GET, "/api/clientes/buscar", cajero, null).andExpect(status().isBadRequest()));
        sinDetalle(pedir(HttpMethod.GET, "/api/ventas?fecha=ayer", cajero, null).andExpect(status().isBadRequest()));
        pedir(HttpMethod.PUT, "/api/clientes/999999", admin, "{\"nombreCompleto\":\"Rosa\"}").andExpect(status().isNotFound()).andExpect(mensaje("Cliente no encontrado"));
        pedir(HttpMethod.PUT, "/api/marcas/999999", admin, "{\"nombre\":\"X\"}").andExpect(status().isNotFound()).andExpect(mensaje("Marca no encontrada"));
    }

    @Test
    void loQueYaSeUsaNoSeEliminaYLoDice() throws Exception {
        Producto p = variantes.findById(producto("UNIDAD", "1")).orElseThrow().getProducto();
        for (String ruta : List.of("/api/categorias/" + p.getCategoria().getId(), "/api/marcas/" + p.getMarca().getId())) {
            pedir(HttpMethod.DELETE, ruta, admin, null).andExpect(status().isBadRequest())
                    .andExpect(content().string("No se puede eliminar porque ya se usa en otros registros."));
        }
    }

    @Test
    void losMensajesLleganSinElNombreInternoDelCampo() throws Exception {
        pedir(HttpMethod.POST, "/api/productos", admin, "{\"nombre\":\"AB\",\"tieneVencimiento\":false,\"categoriaId\":1,\"marcaId\":1,\"unidadMedidaId\":1,\"precioCompra\":5,\"precioVenta\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El nombre del producto debe tener entre 3 y 100 letras. El precio de venta debe ser mayor a 0."));
    }

    /** Fallas que ninguna ruta real provoca: se mira qué responde el manejador que Spring elegiría. */
    @Test
    void loInesperadoEs500YLaEntidadInvalidaEs400() throws Exception {
        for (Exception e : List.of(new NullPointerException(), new RuntimeException("Column 'x' not found"), new IllegalStateException("bean no encontrado"))) {
            assertEquals(ResponseEntity.status(500).body("Error interno del servidor."), responder(e));
        }
        var invalida = new ConstraintViolationException(Validation.buildDefaultValidatorFactory().getValidator().validate(new Marca()));
        // La segunda es como llega cuando la entidad se revisa recién al confirmar
        for (Exception e : List.of(invalida, new TransactionSystemException("Could not commit", new RollbackException(invalida)))) {
            ProblemDetail r = (ProblemDetail) responder(e);
            assertEquals(400, r.getStatus());
            assertEquals("El nombre de la marca es obligatorio.", r.getDetail());
        }
        assertEquals(500, ((ProblemDetail) responder(new TransactionSystemException("Se cayó la conexión"))).getStatus());
    }

    static Object responder(Exception e) throws Exception {
        return new ExceptionHandlerMethodResolver(GlobalExceptionHandler.class).resolveMethod(e).invoke(new GlobalExceptionHandler(), e);
    }

    // ---------- ventas ----------

    @Test
    void laVentaSeRevisaTambienEnElServidor() throws Exception {
        long collar = producto("UNIDAD", "20"), kilo = producto("KILOGRAMO", "20");
        abrir("100").andExpect(status().isOk());

        vender(kilo, "1.255", "EFECTIVO").andExpect(status().isBadRequest());
        linea("{\"varianteId\":%d,\"tipoItem\":\"PRODUCTO\",\"cantidad\":1,\"precioUnitarioPactado\":10.001,\"tipoPrecio\":\"PUBLICO\"}".formatted(collar), "10.00", "10.00", "EFECTIVO").andExpect(status().isBadRequest());
        linea(item(collar, "1"), "10", "9.999", "EFECTIVO").andExpect(status().isBadRequest());
        linea(item(collar, "1").replace("\"varianteId\":" + collar + ",", ""), "10", "10", "EFECTIVO").andExpect(status().isBadRequest()).andExpect(mensaje("producto"));
        linea("{\"tipoItem\":\"SERVICIO\",\"cantidad\":1,\"precioUnitarioPactado\":10,\"tipoPrecio\":\"PUBLICO\"}", "10", "10", "EFECTIVO").andExpect(status().isBadRequest()).andExpect(mensaje("servicio"));
        vender(collar, "1", "CREDITO_DEVOLUCION").andExpect(status().isBadRequest()).andExpect(mensaje("Yape"));

        assertMonto("20", stock(collar));
        assertCaja("100", "0");
    }

    @Test
    void seCobraYSeDevuelveHastaLosDiezCentimos() throws Exception {
        long kilo = producto("KILOGRAMO", "5");
        abrir("0").andExpect(status().isOk());
        String item = item(kilo, "0.25").replace("Pactado\":10", "Pactado\":5.5"); // 1.375
        linea(item, "1.38", "1.38", "EFECTIVO").andExpect(status().isBadRequest()).andExpect(mensaje("S/ 1.40"));
        String venta = texto(linea(item, "1.4", "1.4", "EFECTIVO").andExpect(status().isOk()));
        assertCaja("1.40", "0");
        // Quedan 0.15 × 5.5 = 0.825: se queda en 0.80 y salen 0.60
        pedir(HttpMethod.POST, "/api/ventas/" + JsonPath.read(venta, "$.id") + "/devolver", admin,
                "{\"detalleId\":" + JsonPath.read(venta, "$.productos[0].id") + ",\"cantidad\":0.1,\"devueltaVista\":0,\"motivo\":\"Sobró\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0.8));
        assertCaja("0.80", "0");
    }

    @Test
    void loEnteroNoSeVendeEnFracciones() throws Exception {
        long collar = producto("UNIDAD", "20"), kilo = producto("KILOGRAMO", "20"), rollo = producto("ROLLO", "7.5");
        abrir("0").andExpect(status().isOk());
        vender(collar, "0.5", "YAPE").andExpect(status().isBadRequest()).andExpect(mensaje("unidades enteras"));
        assertMonto("20", stock(collar));
        String venta = texto(vender(collar, "2.00", "YAPE").andExpect(status().isOk()));
        String ruta = "/api/ventas/" + JsonPath.read(venta, "$.id") + "/devolver";
        String devolucion = "{\"detalleId\":" + JsonPath.read(venta, "$.productos[0].id") + ",\"cantidad\":%s,\"devueltaVista\":0,\"motivo\":\"No le quedó\"}";
        pedir(HttpMethod.POST, ruta, admin, devolucion.formatted("0.5")).andExpect(status().isBadRequest()).andExpect(mensaje("unidades enteras"));
        pedir(HttpMethod.POST, ruta, admin, devolucion.formatted("1")).andExpect(status().isOk());
        vender(kilo, "0.25", "YAPE").andExpect(status().isOk());
        vender(rollo, "0.5", "YAPE").andExpect(status().isOk()); // tenía 7.5: sí se fracciona
        vender(rollo, "0.5", "YAPE").andExpect(status().isBadRequest()); // ya quedó en 7

        // Lo vencido no cuenta: en pantalla se ven 7.5
        long cinta = producto("ROLLO", "7.5");
        LoteProducto vencido = new LoteProducto();
        vencido.setVariante(variantes.findById(cinta).orElseThrow());
        vencido.setFechaIngreso(LocalDate.now().minusDays(9));
        vencido.setFechaVencimiento(LocalDate.now().minusDays(1));
        vencido.setStockActual(new BigDecimal("0.5"));
        lotes.save(vencido);
        vender(cinta, "0.5", "YAPE").andExpect(status().isOk());
    }

    @Test
    void unAbonoNoSePagaConCreditoDeDevolucion() throws Exception {
        long collar = producto("UNIDAD", "20");
        abrir("0").andExpect(status().isOk());
        long cliente = id(pedir(HttpMethod.POST, "/api/clientes", admin, "{\"nombreCompleto\":\"Rosa Quispe\",\"limiteCredito\":50}").andExpect(status().isOk()));
        pedir(HttpMethod.POST, "/api/ventas", cajero, "{\"clienteId\":%d,\"montoTotal\":10,\"detalles\":[%s],\"pagos\":[]}".formatted(cliente, item(collar, "1"))).andExpect(status().isOk());
        String abono = "{\"monto\":10,\"metodoPago\":\"%s\"}";
        pedir(HttpMethod.POST, "/api/clientes/" + cliente + "/abono", cajero, abono.formatted("CREDITO_DEVOLUCION")).andExpect(status().isBadRequest()).andExpect(mensaje("Yape"));
        assertCaja("0", "0");
        pedir(HttpMethod.POST, "/api/clientes/" + cliente + "/abono", cajero, abono.formatted("PLIN")).andExpect(status().isOk());
        assertCaja("0", "10");
    }

    // ---------- clientes, marcas y unidades ----------

    @Test
    void losDatosDelClienteSeRevisanAlCrearYAlEditar() throws Exception {
        String datos = "{\"nombreCompleto\":\"%s\",\"limiteCredito\":%s}";
        long cliente = id(pedir(HttpMethod.POST, "/api/clientes", admin, datos.formatted("Agüero & Hijos S.A.C. - Tienda 2/3 (Puno)", "null")).andExpect(status().isOk())
                .andExpect(jsonPath("$.limiteCredito").value(0)));
        String ruta = "/api/clientes/" + cliente;
        for (String malo : List.of("", "   ", "12345", "Al", "x".repeat(101), "Rosa <b>")) {
            pedir(HttpMethod.POST, "/api/clientes", admin, datos.formatted(malo, "0")).andExpect(status().isBadRequest());
            pedir(HttpMethod.PUT, ruta, admin, datos.formatted(malo, "0")).andExpect(status().isBadRequest());
        }
        pedir(HttpMethod.PUT, ruta, admin, "{}").andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, ruta, admin, datos.formatted("Rosa", "1000000")).andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, ruta, admin, datos.formatted("Rosa", "-1")).andExpect(status().isBadRequest());
        pedir(HttpMethod.PUT, ruta, admin, datos.formatted("Rosa", "5000")).andExpect(status().isOk());

        // Sin límite se conserva el que tenía, y quien vende sí puede corregir el nombre
        pedir(HttpMethod.PUT, ruta, cajero, datos.formatted("Rosa Díaz", "null")).andExpect(status().isOk());
        assertMonto("5000", clientes.findById(cliente).orElseThrow().getLimiteCredito());
        pedir(HttpMethod.PUT, ruta, cajero, datos.formatted("Rosa Díaz", "10")).andExpect(status().isBadRequest()).andExpect(mensaje("administrador"));
    }

    @Test
    void lasMarcasNoSeRepitenYLasUnidadesSonFijas() throws Exception {
        pedir(HttpMethod.POST, "/api/unidades", admin, "{}").andExpect(status().is4xxClientError());
        assertTrue(texto(pedir(HttpMethod.GET, "/api/unidades/todas", admin, null).andExpect(status().isOk())).contains("MILILITROS"));
        for (String ruta : List.of("/api/marcas")) {
            String una = unico(), otra = unico(), datos = "{\"nombre\":\"%s\",\"abreviatura\":\"XX\"}";
            pedir(HttpMethod.POST, ruta, admin, datos.formatted(una)).andExpect(status().isOk());
            pedir(HttpMethod.POST, ruta, admin, datos.formatted(una.toLowerCase())).andExpect(status().isBadRequest()).andExpect(mensaje("ya existe"));
            long id = id(pedir(HttpMethod.POST, ruta, admin, datos.formatted(otra)).andExpect(status().isOk()));
            pedir(HttpMethod.PUT, ruta + "/" + id, admin, datos.formatted(una)).andExpect(status().isBadRequest()).andExpect(mensaje("Ya existe otra"));
            pedir(HttpMethod.PUT, ruta + "/" + id, admin, datos.formatted(otra)).andExpect(status().isOk());
        }
    }

    // ---------- ayudas ----------

    ResultActions pedir(HttpMethod metodo, String ruta, String token, String cuerpo) throws Exception {
        var pedido = request(metodo, ruta).contentType(MediaType.APPLICATION_JSON);
        if (token != null) pedido.header("Authorization", "Bearer " + token);
        if (cuerpo != null) pedido.content(cuerpo);
        return mvc.perform(pedido);
    }

    String entrar(String usuario, String clave) throws Exception {
        return JsonPath.read(texto(pedir(HttpMethod.POST, "/api/auth/login", null,
                "{\"nombreUsuario\":\"%s\",\"contrasena\":\"%s\"}".formatted(usuario, clave)).andExpect(status().isOk())), "$.token");
    }

    static String texto(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static long id(ResultActions r) throws Exception {
        return ((Number) JsonPath.read(texto(r), "$.id")).longValue();
    }

    static org.springframework.test.web.servlet.ResultMatcher mensaje(String parte) {
        return r -> assertTrue(r.getResponse().getContentAsString(StandardCharsets.UTF_8).contains(parte), r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    static void sinDetalle(ResultActions r) throws Exception {
        String cuerpo = texto(r);
        assertFalse(cuerpo.isBlank());
        assertFalse(cuerpo.matches("(?s).*(Exception|java\\.|JSON|static resource|parameter|supported|Error interno).*"), cuerpo);
    }

    ResultActions abrir(String monto) throws Exception {
        return pedir(HttpMethod.POST, "/api/arqueos/abrir", cajero, "{\"saldoInicialEfectivo\":%s}".formatted(monto));
    }

    ResultActions cerrar(String contado, String motivo) throws Exception {
        return pedir(HttpMethod.POST, "/api/arqueos/cerrar", cajero,
                "{\"saldoRealEfectivo\":%s,\"justificacionDiferencia\":%s}".formatted(contado, motivo));
    }

    ResultActions gastar(String monto) throws Exception {
        return pedir(HttpMethod.POST, "/api/gastos", cajero, "{\"descripcion\":\"Pasaje\",\"monto\":%s}".formatted(monto));
    }

    static String item(long variante, String cantidad) {
        return "{\"varianteId\":%d,\"tipoItem\":\"PRODUCTO\",\"cantidad\":%s,\"precioUnitarioPactado\":10,\"tipoPrecio\":\"PUBLICO\"}".formatted(variante, cantidad);
    }

    ResultActions linea(String item, String total, String pagado, String metodo) throws Exception {
        return pedir(HttpMethod.POST, "/api/ventas", cajero,
                "{\"montoTotal\":%s,\"detalles\":[%s],\"pagos\":[{\"monto\":%s,\"metodoPago\":\"%s\"}]}".formatted(total, item, pagado, metodo));
    }

    ResultActions vender(long variante, String cantidad, String metodo) throws Exception {
        String total = new BigDecimal(cantidad).multiply(BigDecimal.TEN).setScale(2, java.math.RoundingMode.HALF_UP).toString();
        return linea(item(variante, cantidad), total, total, metodo);
    }

    static String unico() {
        return "P" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    /** Producto que cuesta 5, se vende a 10 y no vence. Devuelve su presentación base, con ese stock. */
    long producto(String nombreUnidad, String stock) throws Exception {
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
        String json = texto(pedir(HttpMethod.POST, "/api/productos", admin, """
                {"nombre":"%s","tieneVencimiento":false,"categoriaId":%d,"marcaId":%d,"unidadMedidaId":%d,"precioCompra":5,"precioVenta":10}
                """.formatted(unico(), categorias.save(c).getId(), marcas.save(m).getId(), u.getId())).andExpect(status().isOk()));
        long variante = ((Number) JsonPath.read(json, "$.presentaciones[0].id")).longValue();
        pedir(HttpMethod.POST, "/api/productos/lotes", admin, "{\"varianteId\":%d,\"cantidad\":%s}".formatted(variante, stock)).andExpect(status().isOk());
        return variante;
    }

    BigDecimal stock(long variante) {
        return lotes.conStock(variante).stream().map(LoteProducto::getStockActual).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal gastosDeHoy() throws Exception {
        String json = texto(pedir(HttpMethod.GET, "/api/dashboard/resumen", admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.dineroEnCaja").doesNotExist()).andExpect(jsonPath("$.cantidadProductosBajoStock").doesNotExist()));
        return new BigDecimal(JsonPath.read(json, "$.totalGastosHoy").toString());
    }

    static ArqueoCaja cajaAbierta() {
        ArqueoCaja caja = new ArqueoCaja();
        caja.setFechaApertura(LocalDateTime.now());
        caja.setSaldoInicialEfectivo(BigDecimal.TEN);
        caja.setSaldoEsperadoEfectivo(BigDecimal.TEN);
        caja.setSaldoEsperadoDigital(BigDecimal.ZERO);
        caja.setEstado(ArqueoCaja.EstadoCaja.ABIERTA);
        return caja;
    }

    List<ArqueoCaja> abiertas() {
        return cajas.findAll().stream().filter(c -> c.getEstado() == ArqueoCaja.EstadoCaja.ABIERTA).toList();
    }

    void cerrarTodas() {
        abiertas().forEach(c -> {
            c.setEstado(ArqueoCaja.EstadoCaja.CERRADA);
            cajas.save(c);
        });
    }

    void assertCaja(String efectivo, String digital) {
        assertEquals(1, abiertas().size());
        assertMonto(efectivo, abiertas().getFirst().getSaldoEsperadoEfectivo());
        assertMonto(digital, abiertas().getFirst().getSaldoEsperadoDigital());
    }

    static void assertMonto(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "esperado " + esperado + ", hay " + real);
    }

    static void esperar(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
