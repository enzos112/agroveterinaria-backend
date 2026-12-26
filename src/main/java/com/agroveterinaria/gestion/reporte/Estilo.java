package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.model.Gasto.CategoriaGasto;

import java.awt.Color;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Colores del sistema (index.css) y textos que comparten el PDF y el Excel. */
final class Estilo {

    // Los mismos datos que src/lib/negocio.js en el front
    static final String NEGOCIO = "Agroveterinaria El Amigo";
    static final String CONTACTO = "Teléfonos: 953959545 / 942165578";
    static final String TITULO = "Reporte de ventas y ganancias";

    static final Color BOSQUE = new Color(0x1F4D37);
    static final Color MUSGO = new Color(0x2E6B4E);
    static final Color VERDE = new Color(0x0E8C41);
    static final Color MENTA = new Color(0x9CCBB6);
    static final Color MENTA_SUAVE = new Color(0xDCEBDD);
    static final Color SOL = new Color(0xF5C451);
    static final Color MARFIL = new Color(0xF5F3EC);
    static final Color ROJO = new Color(0xB7191C);
    static final Color ROJO_SUAVE = new Color(0xFBE4E2);
    static final Color TEXTO = new Color(0x1C2420);
    static final Color GRIS = new Color(0x5B6660);
    static final Color LINEA = new Color(0xD9DED9);

    private static final Locale PERU = Locale.of("es", "PE");
    private static final DateTimeFormatter LARGA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PERU);
    private static final DateTimeFormatter CON_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm", PERU);

    private Estilo() {}

    static String soles(BigDecimal monto) {
        return (monto.signum() < 0 ? "-S/ " : "S/ ") + numero("#,##0.00", monto.abs());
    }

    static String cantidad(BigDecimal valor) {
        return numero("#,##0.##", valor);
    }

    static String porcentaje(BigDecimal margen) {
        return numero("0.0", margen.movePointRight(2)) + "%";
    }

    static String numero(String formato, BigDecimal valor) {
        return new DecimalFormat(formato, DecimalFormatSymbols.getInstance(Locale.US)).format(valor);
    }

    static String periodo(Reporte r) {
        return r.desde().equals(r.hasta()) ? LARGA.format(r.desde()) : "Del " + LARGA.format(r.desde()) + " al " + LARGA.format(r.hasta());
    }

    static String fecha(LocalDate fecha, boolean porMes) {
        return fecha.format(DateTimeFormatter.ofPattern(porMes ? "MMMM yyyy" : "EEE dd/MM/yyyy", PERU));
    }

    static String fechaCorta(LocalDate fecha, boolean porMes) {
        return fecha.format(DateTimeFormatter.ofPattern(porMes ? "MM/yy" : "dd/MM", PERU));
    }

    static String generado() {
        return "Generado el " + CON_HORA.format(LocalDateTime.now());
    }

    static String categoria(CategoriaGasto categoria) {
        return switch (categoria) {
            case INSUMOS -> "Insumos";
            case TRANSPORTE -> "Transporte";
            case OTROS -> "Otros";
        };
    }

    static String nombreNeta(Reporte r) {
        return r.resumen().gananciaNeta().signum() < 0 ? "Pérdida" : "Ganancia neta";
    }

    static String notas(Reporte r) {
        long aproximados = r.resumen().costosAproximados();
        return "Las ventas incluyen lo fiado, aunque falte cobrarlo. No cuentan las ventas anuladas ni lo devuelto. "
                + "La ganancia no descuenta productos vencidos ni faltantes de inventario."
                + (aproximados == 0 ? "" : " Hay " + aproximados + (aproximados == 1 ? " producto vendido" : " productos vendidos")
                + " antes de que el sistema guardara el costo: ahí se usó el costo actual, así que esa ganancia es aproximada.");
    }
}
