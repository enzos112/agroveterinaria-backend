package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.Reporte.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;

import java.awt.Color;
import java.math.BigDecimal;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Libro con cuatro hojas. Los totales son fórmulas, para que sigan bien si alguien corrige una celda. */
public class ReporteExcel extends ExcelBase {

    private final Reporte r;

    public ReporteExcel(Reporte reporte) {
        super(TITULO, periodo(reporte.desde(), reporte.hasta()));
        this.r = reporte;
    }

    @Override
    protected void contenido() {
        resumen();
        periodos();
        productos();
        menosVendidos();
        gastos();
    }

    // ---------- hojas ----------

    private void resumen() {
        Resumen s = r.resumen();
        XSSFSheet hoja = hoja("Resumen", AZUL, 34, 20, 20, 20);
        int f = 4;

        String[] titulos = {"Vendiste", "Ganancia bruta", "Gastos y fletes", nombreNeta(r)};
        BigDecimal[] montos = {s.ventas(), s.gananciaBruta(), s.gastos().add(s.fletes()), s.gananciaNeta()};
        String[] detalles = {s.cantidadVentas() + (s.cantidadVentas() == 1 ? " venta" : " ventas"), porcentaje(s.margen()) + " de lo vendido",
                r.gastos().size() + (r.gastos().size() == 1 ? " gasto" : " gastos"), "Después de costos y gastos"};
        Color[] fondos = {AZUL_SUAVE, GRIS_SUAVE, AZUL_SUAVE, s.gananciaNeta().signum() < 0 ? ROJO : TINTA};
        for (int i = 0; i < 4; i++) tarjeta(hoja, f, i, titulos[i], montos[i], SOLES_SIN_ROJO, detalles[i], fondos[i]);
        f += 4;

        f = seccion(hoja, f, 4, "Cómo se forma tu ganancia");
        int ventas = f + 1;
        renglon(hoja, f++, "Ventas", s.ventas(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Menos: costo de lo vendido", s.costo().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Ganancia bruta", "=B" + ventas + "+B" + (ventas + 1), AZUL_SUAVE, TINTA);
        renglon(hoja, f++, "Menos: gastos", s.gastos().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Menos: fletes de compras", s.fletes().negate(), Color.WHITE, TEXTO);
        renglon(hoja, f++, nombreNeta(r), "=SUM(B" + (ventas + 2) + ":B" + (ventas + 4) + ")", s.gananciaNeta().signum() < 0 ? ROJO : TINTA, Color.WHITE);
        f++;

        f = seccion(hoja, f, 4, "Datos útiles");
        renglon(hoja, f++, "Venta promedio", s.ventaPromedio(), Color.WHITE, TEXTO);
        renglon(hoja, f++, "Descuentos, ya restados", s.descuentos(), Color.WHITE, TEXTO);
        poner(hoja, f, 0, "Margen sobre lo vendido", dato(Color.WHITE, HorizontalAlignment.LEFT, TEXTO_LIBRE));
        poner(hoja, f++, 1, s.margen(), dato(Color.WHITE, HorizontalAlignment.RIGHT, PORCENTAJE));
        f++;

        f = seccion(hoja, f, 4, "Gastos por categoría");
        f = tabla(hoja, f, new String[]{"Categoría", "Gastos", "Monto"}, new String[]{TEXTO_LIBRE, ENTERO, SOLES},
                r.gastosPorCategoria().stream().map(g -> new Object[]{categoria(g.categoria()), g.cantidad(), g.monto()}).toList(),
                "No hubo gastos en estas fechas.", "Total", "=SUM(B{a}:B{z})", "=SUM(C{a}:C{z})");
        f++;

        nota(hoja, f, 4, notas(r.resumen().costosAproximados()));
    }

    private void periodos() {
        XSSFSheet hoja = hoja(r.porMes() ? "Ventas por mes" : "Ventas por día", AZUL_MEDIO, 20, 12, 17, 17, 17, 12);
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
        serie.setFillProperties(relleno(AZUL));
        grafico.plot(barras);
        grafico.setAutoTitleDeleted(true);
        grafico.getCTChartSpace().addNewRoundedCorners().setVal(false);
        // Sin esto los ejes usan el formato de las celdas y no el corto
        var area = grafico.getCTChart().getPlotArea();
        area.getCatAxArray(0).getNumFmt().setSourceLinked(false);
        area.getValAxArray(0).getNumFmt().setSourceLinked(false);
    }

    private void productos() {
        XSSFSheet hoja = hoja("Productos", AZUL_CLARO, 44, 13, 17, 17, 17, 12);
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
                formato.createConditionalFormattingRule(new XSSFColor(rgb(AZUL_MEDIO), null)));
    }

    private void menosVendidos() {
        XSSFSheet hoja = hoja("Menos vendidos", AZUL_CLARO, 44, 17, 14, 18, 17, 18);
        tabla(hoja, 4, new String[]{"Producto", "Vendido", "Te queda", "Unidad", "Te costó", "Última venta"},
                new String[]{TEXTO_LIBRE, SOLES, CANTIDAD, TEXTO_LIBRE, SOLES, "dd/mm/yyyy"},
                r.menosVendidos().stream().map(p -> new Object[]{p.nombre(), p.ventas(), p.stock(), p.unidad(), p.valor(), p.ultimaVenta()}).toList(),
                "No hay productos con stock.");
        hoja.createFreezePane(1, 5);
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

    private void renglon(XSSFSheet hoja, int fila, String texto, Object monto, Color fondo, Color letra) {
        boolean negrita = fondo != Color.WHITE;
        poner(hoja, fila, 0, texto, estilo(fondo, letra, negrita, 11, HorizontalAlignment.LEFT, TEXTO_LIBRE, LINEA));
        XSSFCellStyle estilo = estilo(fondo, letra, negrita, 11, HorizontalAlignment.RIGHT, SOLES_SIN_ROJO, LINEA);
        if (monto instanceof String formula) {
            poner(hoja, fila, 1, null, estilo);
            hoja.getRow(fila).getCell(1).setCellFormula(formula.substring(1));
        } else {
            poner(hoja, fila, 1, monto, estilo);
        }
    }

    private static BigDecimal division(BigDecimal parte, BigDecimal total) {
        return total.signum() == 0 ? BigDecimal.ZERO : parte.divide(total, 4, java.math.RoundingMode.HALF_UP);
    }

    private static XDDFSolidFillProperties relleno(Color color) {
        return new XDDFSolidFillProperties(XDDFColor.from(rgb(color)));
    }
}
