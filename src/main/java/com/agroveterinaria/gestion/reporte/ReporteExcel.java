package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.Reporte.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Libro con cuatro hojas. Los totales son fórmulas, para que sigan bien si alguien corrige una celda. */
public class ReporteExcel {

    private static final String SOLES = "\"S/ \"#,##0.00;[Red]-\"S/ \"#,##0.00";
    private static final String CANTIDAD = "#,##0.##";
    private static final String ENTERO = "#,##0";
    private static final String PORCENTAJE = "0.0%";
    private static final String TEXTO_LIBRE = "General";

    private final Reporte r;
    private final XSSFWorkbook libro = new XSSFWorkbook();
    private final Map<String, XSSFCellStyle> estilos = new HashMap<>();

    public ReporteExcel(Reporte reporte) {
        this.r = reporte;
    }

    public byte[] generar() {
        try (libro; var salida = new ByteArrayOutputStream()) {
            resumen();
            periodos();
            productos();
            gastos();
            libro.getCreationHelper().createFormulaEvaluator().evaluateAll();
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---------- hojas ----------

    private void resumen() {
        Resumen s = r.resumen();
        XSSFSheet hoja = hoja("Resumen", VERDE, 34, 20, 20, 20);
        int f = 4;

        String[] titulos = {"Vendiste", "Ganancia bruta", "Gastos y fletes", nombreNeta(r)};
        BigDecimal[] montos = {s.ventas(), s.gananciaBruta(), s.gastos().add(s.fletes()), s.gananciaNeta()};
        String[] detalles = {s.cantidadVentas() + (s.cantidadVentas() == 1 ? " venta" : " ventas"), porcentaje(s.margen()) + " de lo vendido",
                r.gastos().size() + (r.gastos().size() == 1 ? " gasto" : " gastos"), "Después de costos y gastos"};
        Color[] fondos = {VERDE, MUSGO, SOL, s.gananciaNeta().signum() < 0 ? ROJO : BOSQUE};
        for (int i = 0; i < 4; i++) {
            Color letra = i == 2 ? TEXTO : Color.WHITE;
            poner(hoja, f, i, titulos[i], estilo(fondos[i], letra, false, 10, HorizontalAlignment.CENTER, TEXTO_LIBRE, null));
            poner(hoja, f + 1, i, montos[i], estilo(fondos[i], letra, true, 16, HorizontalAlignment.CENTER, "\"S/ \"#,##0.00;-\"S/ \"#,##0.00", null));
            poner(hoja, f + 2, i, detalles[i], estilo(fondos[i], letra, false, 9, HorizontalAlignment.CENTER, TEXTO_LIBRE, null));
        }
        hoja.getRow(f + 1).setHeightInPoints(28);
        f += 4;

        f = seccion(hoja, f, 4, "Cómo se forma tu ganancia");
        int ventas = f + 1;
        renglon(hoja, f++, "Ventas", s.ventas(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Menos: costo de lo vendido", s.costo().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Ganancia bruta", "=B" + ventas + "+B" + (ventas + 1), MENTA_SUAVE, BOSQUE);
        renglon(hoja, f++, "Menos: gastos", s.gastos().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Menos: fletes de compras", s.fletes().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, nombreNeta(r), "=SUM(B" + (ventas + 2) + ":B" + (ventas + 4) + ")", s.gananciaNeta().signum() < 0 ? ROJO : BOSQUE, Color.WHITE);
        f++;

        f = seccion(hoja, f, 4, "Datos útiles");
        renglon(hoja, f++, "Venta promedio", s.ventaPromedio(), Color.WHITE, TEXTO);
        poner(hoja, f, 0, "Margen sobre lo vendido", dato(Color.WHITE, HorizontalAlignment.LEFT, TEXTO_LIBRE));
        poner(hoja, f++, 1, s.margen(), dato(Color.WHITE, HorizontalAlignment.RIGHT, PORCENTAJE));
        f++;

        f = seccion(hoja, f, 4, "Gastos por categoría");
        f = tabla(hoja, f, new String[]{"Categoría", "Gastos", "Monto"}, new String[]{TEXTO_LIBRE, ENTERO, SOLES},
                r.gastosPorCategoria().stream().map(g -> new Object[]{categoria(g.categoria()), g.cantidad(), g.monto()}).toList(),
                "No hubo gastos en estas fechas.", "Total", "=SUM(B{a}:B{z})", "=SUM(C{a}:C{z})");
        f++;

        XSSFCellStyle nota = estilo(MARFIL, GRIS, false, 9, HorizontalAlignment.LEFT, TEXTO_LIBRE, null);
        nota.setWrapText(true);
        for (int i = 0; i < 4; i++) poner(hoja, f, i, i == 0 ? notas(r) : null, nota);
        hoja.addMergedRegion(new CellRangeAddress(f, f, 0, 3));
        hoja.getRow(f).setHeightInPoints(64);
    }

    private void periodos() {
        XSSFSheet hoja = hoja(r.porMes() ? "Ventas por mes" : "Ventas por día", MENTA, 20, 12, 17, 17, 17, 12);
        int f = 4;
        boolean conGrafico = r.periodos().size() > 1;
        if (conGrafico) f = seccion(hoja, f, 6, r.porMes() ? "Lo que vendiste cada mes" : "Lo que vendiste cada día") + 16;
        int titulos = f;
        tabla(hoja, f, new String[]{r.porMes() ? "Mes" : "Día", "Ventas", "Vendido", "Costo", "Ganancia", "Margen"},
                new String[]{r.porMes() ? "mmm yyyy" : "ddd dd/mm/yyyy", ENTERO, SOLES, SOLES, SOLES, PORCENTAJE},
                r.periodos().stream().map(p -> new Object[]{p.fecha(), p.cantidadVentas(), p.ventas(), p.costo(), p.ganancia(), division(p.ganancia(), p.ventas())}).toList(),
                "", "Total", "=SUM(B{a}:B{z})", "=SUM(C{a}:C{z})", "=SUM(D{a}:D{z})", "=SUM(E{a}:E{z})", "=IF(C{t}=0,0,E{t}/C{t})");
        if (conGrafico) grafico(hoja, titulos - 16, titulos + 1, titulos + r.periodos().size());
        else hoja.createFreezePane(0, titulos + 1);
        if (r.periodos().size() <= 36) hoja.getPrintSetup().setFitHeight((short) 1);
    }

    private void grafico(XSSFSheet hoja, int fila, int primera, int ultima) {
        XSSFChart grafico = hoja.createDrawingPatriarch().createChart(new XSSFClientAnchor(0, 0, 0, 0, 0, fila, 6, fila + 15));
        XDDFCategoryAxis abajo = grafico.createCategoryAxis(AxisPosition.BOTTOM);
        abajo.setNumberFormat(r.porMes() ? "mm/yy" : "dd/mm");
        XDDFValueAxis izquierda = grafico.createValueAxis(AxisPosition.LEFT);
        izquierda.setCrosses(AxisCrosses.AUTO_ZERO);
        izquierda.setCrossBetween(AxisCrossBetween.BETWEEN);
        izquierda.setNumberFormat("\"S/ \"#,##0");
        izquierda.setMinimum(0);
        izquierda.getOrAddMajorGridProperties().setLineProperties(new org.apache.poi.xddf.usermodel.XDDFLineProperties(relleno(LINEA)));

        XDDFBarChartData barras = (XDDFBarChartData) grafico.createData(ChartTypes.BAR, abajo, izquierda);
        barras.setBarDirection(BarDirection.COL);
        barras.setVaryColors(false);
        barras.setGapWidth(45);
        var serie = barras.addSeries(
                XDDFDataSourcesFactory.fromNumericCellRange(hoja, new CellRangeAddress(primera, ultima, 0, 0)),
                XDDFDataSourcesFactory.fromNumericCellRange(hoja, new CellRangeAddress(primera, ultima, 2, 2)));
        serie.setTitle("Vendido", null);
        serie.setFillProperties(relleno(VERDE));
        grafico.plot(barras);
        grafico.setAutoTitleDeleted(true);
        grafico.getCTChartSpace().addNewRoundedCorners().setVal(false);
        // Sin esto los ejes usan el formato de las celdas y no el corto
        var area = grafico.getCTChart().getPlotArea();
        area.getCatAxArray(0).getNumFmt().setSourceLinked(false);
        area.getValAxArray(0).getNumFmt().setSourceLinked(false);
    }

    private void productos() {
        XSSFSheet hoja = hoja("Productos", SOL, 44, 13, 17, 17, 17, 12);
        int f = 4;
        int n = r.productos().size();
        tabla(hoja, f, new String[]{"Producto", "Cantidad", "Vendido", "Costo", "Ganancia", "Margen"},
                new String[]{TEXTO_LIBRE, CANTIDAD, SOLES, SOLES, SOLES, PORCENTAJE},
                r.productos().stream().map(p -> new Object[]{p.nombre(), p.cantidad(), p.ventas(), p.costo(), p.ganancia(), p.margen()}).toList(),
                "No hubo ventas en estas fechas.", "Total", null, "=SUM(C{a}:C{z})", "=SUM(D{a}:D{z})", "=SUM(E{a}:E{z})", "=IF(C{t}=0,0,E{t}/C{t})");
        hoja.createFreezePane(1, f + 1);
        if (n == 0) return;
        hoja.setAutoFilter(new CellRangeAddress(f, f + n, 0, 5));
        var formato = hoja.getSheetConditionalFormatting();
        formato.addConditionalFormatting(new CellRangeAddress[]{new CellRangeAddress(f + 1, f + n, 4, 4)},
                formato.createConditionalFormattingRule(new XSSFColor(rgb(MENTA), null)));
    }

    private void gastos() {
        XSSFSheet hoja = hoja("Gastos", ROJO, 20, 50, 16, 17);
        tabla(hoja, 4, new String[]{"Fecha", "Descripción", "Categoría", "Monto"}, new String[]{"dd/mm/yyyy hh:mm", TEXTO_LIBRE, TEXTO_LIBRE, SOLES},
                r.gastos().stream().map(g -> new Object[]{g.fecha(), g.descripcion(), categoria(g.categoria()), g.monto()}).toList(),
                "No hubo gastos en estas fechas.", "Total", null, null, "=SUM(D{a}:D{z})");
        hoja.createFreezePane(0, 5);
        if (!r.gastos().isEmpty()) hoja.setAutoFilter(new CellRangeAddress(4, 4 + r.gastos().size(), 0, 3));
    }

    // ---------- piezas ----------

    /** Hoja con el encabezado del negocio en las filas 1 a 3. */
    private XSSFSheet hoja(String nombre, Color pestana, int... anchos) {
        XSSFSheet hoja = libro.createSheet(nombre);
        hoja.setDisplayGridlines(false);
        hoja.setTabColor(new XSSFColor(rgb(pestana), null));
        for (int i = 0; i < anchos.length; i++) hoja.setColumnWidth(i, anchos[i] * 256);
        banda(hoja, 0, anchos.length, NEGOCIO, estilo(BOSQUE, Color.WHITE, true, 18, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 32);
        banda(hoja, 1, anchos.length, TITULO + "  |  " + nombre, estilo(MUSGO, Color.WHITE, true, 11, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 20);
        banda(hoja, 2, anchos.length, periodo(r) + "  |  " + generado(), estilo(SOL, TEXTO, false, 10, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 18);
        hoja.setFitToPage(true);
        hoja.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        hoja.getPrintSetup().setFitHeight((short) 0);
        hoja.setHorizontallyCenter(true);
        hoja.getFooter().setLeft(NEGOCIO);
        hoja.getFooter().setRight("Página &P de &N");
        return hoja;
    }

    private void banda(XSSFSheet hoja, int fila, int columnas, String texto, XSSFCellStyle estilo, float alto) {
        for (int i = 0; i < columnas; i++) poner(hoja, fila, i, i == 0 ? texto : null, estilo);
        hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, columnas - 1));
        hoja.getRow(fila).setHeightInPoints(alto);
    }

    private int seccion(XSSFSheet hoja, int fila, int columnas, String titulo) {
        XSSFCellStyle estilo = estilo(Color.WHITE, BOSQUE, true, 13, HorizontalAlignment.LEFT, TEXTO_LIBRE, VERDE);
        for (int i = 0; i < columnas; i++) poner(hoja, fila, i, i == 0 ? titulo : null, estilo);
        hoja.getRow(fila).setHeightInPoints(22);
        return fila + 1;
    }

    private void renglon(XSSFSheet hoja, int fila, String texto, Object monto, Color fondo, Color letra) {
        boolean negrita = fondo != Color.WHITE;
        poner(hoja, fila, 0, texto, estilo(fondo, letra, negrita, 11, HorizontalAlignment.LEFT, TEXTO_LIBRE, LINEA));
        XSSFCellStyle estilo = estilo(fondo, letra, negrita, 11, HorizontalAlignment.RIGHT, "\"S/ \"#,##0.00;-\"S/ \"#,##0.00", LINEA);
        if (monto instanceof String formula) {
            poner(hoja, fila, 1, null, estilo);
            hoja.getRow(fila).getCell(1).setCellFormula(formula.substring(1));
        } else {
            poner(hoja, fila, 1, monto, estilo);
        }
    }

    /** total: textos, o fórmulas con {a} primera fila, {z} última y {t} la del total. Devuelve la fila libre que sigue. */
    private int tabla(XSSFSheet hoja, int fila, String[] titulos, String[] formatos, List<Object[]> datos, String vacio, String... total) {
        int columnas = titulos.length;
        for (int i = 0; i < columnas; i++) {
            poner(hoja, fila, i, titulos[i], estilo(BOSQUE, Color.WHITE, true, 11, lado(formatos[i]), TEXTO_LIBRE, null));
        }
        hoja.getRow(fila).setHeightInPoints(21);
        hoja.setRepeatingRows(new CellRangeAddress(fila, fila, -1, -1));
        int primera = fila + 1;
        if (datos.isEmpty()) {
            for (int i = 0; i < columnas; i++) poner(hoja, primera, i, i == 0 ? vacio : null, estilo(Color.WHITE, GRIS, false, 10, HorizontalAlignment.CENTER, TEXTO_LIBRE, LINEA));
            hoja.addMergedRegion(new CellRangeAddress(primera, primera, 0, columnas - 1));
            return primera + 1;
        }
        for (int n = 0; n < datos.size(); n++) {
            for (int i = 0; i < columnas; i++) {
                poner(hoja, primera + n, i, datos.get(n)[i], dato(n % 2 == 1 ? MARFIL : Color.WHITE, lado(formatos[i]), formatoDe(formatos[i], datos.get(n)[i])));
            }
        }
        int filaTotal = primera + datos.size();
        for (int i = 0; i < columnas; i++) {
            XSSFCellStyle estilo = estilo(MENTA_SUAVE, BOSQUE, true, 11, i == 0 ? HorizontalAlignment.LEFT : lado(formatos[i]), i == 0 ? TEXTO_LIBRE : formatos[i], BOSQUE);
            boolean formula = total[i] != null && total[i].startsWith("=");
            poner(hoja, filaTotal, i, formula ? null : total[i], estilo);
            if (formula) {
                hoja.getRow(filaTotal).getCell(i).setCellFormula(total[i].substring(1).replace("{a}", "" + (primera + 1))
                        .replace("{z}", "" + filaTotal).replace("{t}", "" + (filaTotal + 1)));
            }
        }
        return filaTotal + 1;
    }

    private static void poner(XSSFSheet hoja, int fila, int columna, Object valor, XSSFCellStyle estilo) {
        XSSFRow f = hoja.getRow(fila) != null ? hoja.getRow(fila) : hoja.createRow(fila);
        XSSFCell celda = f.createCell(columna);
        celda.setCellStyle(estilo);
        switch (valor) {
            case null -> { }
            case Number n -> celda.setCellValue(n.doubleValue());
            case LocalDate d -> celda.setCellValue(d);
            case LocalDateTime d -> celda.setCellValue(d);
            default -> celda.setCellValue(valor.toString());
        }
    }

    /** Sin esto Excel escribe «93.» cuando la cantidad es entera. */
    private static String formatoDe(String formato, Object valor) {
        return formato.equals(CANTIDAD) && ((BigDecimal) valor).stripTrailingZeros().scale() <= 0 ? ENTERO : formato;
    }

    private static HorizontalAlignment lado(String formato) {
        return formato.equals(TEXTO_LIBRE) || formato.contains("yyyy") ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT;
    }

    private static BigDecimal division(BigDecimal parte, BigDecimal total) {
        return total.signum() == 0 ? BigDecimal.ZERO : parte.divide(total, 4, java.math.RoundingMode.HALF_UP);
    }

    private XSSFCellStyle dato(Color fondo, HorizontalAlignment lado, String formato) {
        return estilo(fondo, TEXTO, false, 11, lado, formato, LINEA);
    }

    /** Excel limita los estilos por libro: se reutiliza el que ya existe. */
    private XSSFCellStyle estilo(Color fondo, Color letra, boolean negrita, int tamano, HorizontalAlignment lado, String formato, Color linea) {
        String clave = fondo + "|" + letra + "|" + negrita + "|" + tamano + "|" + lado + "|" + formato + "|" + linea;
        return estilos.computeIfAbsent(clave, k -> {
            XSSFCellStyle e = libro.createCellStyle();
            XSSFFont f = libro.createFont();
            f.setFontName("Calibri");
            f.setFontHeightInPoints((short) tamano);
            f.setBold(negrita);
            f.setColor(new XSSFColor(rgb(letra), null));
            e.setFont(f);
            e.setFillForegroundColor(new XSSFColor(rgb(fondo), null));
            e.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            e.setAlignment(lado);
            e.setVerticalAlignment(VerticalAlignment.CENTER);
            if (lado != HorizontalAlignment.CENTER) e.setIndention((short) 1);
            e.setDataFormat(libro.createDataFormat().getFormat(formato));
            if (linea != null) {
                e.setBorderBottom(linea == VERDE ? BorderStyle.MEDIUM : BorderStyle.THIN);
                e.setBottomBorderColor(new XSSFColor(rgb(linea), null));
            }
            return e;
        });
    }

    private static XDDFSolidFillProperties relleno(Color color) {
        return new XDDFSolidFillProperties(XDDFColor.from(rgb(color)));
    }

    private static byte[] rgb(Color c) {
        return new byte[]{(byte) c.getRed(), (byte) c.getGreen(), (byte) c.getBlue()};
    }
}
