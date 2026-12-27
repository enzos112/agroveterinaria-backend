package com.agroveterinaria.gestion.reporte;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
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

/** Hojas con encabezado, tablas y estilos que comparten todos los libros. */
abstract class ExcelBase {

    protected static final String SOLES = "\"S/ \"#,##0.00;[Red]-\"S/ \"#,##0.00";
    protected static final String SOLES_SIN_ROJO = "\"S/ \"#,##0.00;-\"S/ \"#,##0.00";
    protected static final String CANTIDAD = "#,##0.##";
    protected static final String ENTERO = "#,##0";
    protected static final String PORCENTAJE = "0.0%";
    protected static final String TEXTO_LIBRE = "General";
    /** Texto que se pinta según lo que dice: ver Estilo.tono. */
    protected static final String ESTADO = "@";

    private final String titulo;
    private final String periodo;
    private final XSSFWorkbook libro = new XSSFWorkbook();
    private final Map<String, XSSFCellStyle> estilos = new HashMap<>();

    protected ExcelBase(String titulo, String periodo) {
        this.titulo = titulo;
        this.periodo = periodo;
    }

    protected abstract void contenido();

    public byte[] generar() {
        try (libro; var salida = new ByteArrayOutputStream()) {
            contenido();
            libro.getCreationHelper().createFormulaEvaluator().evaluateAll();
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Hoja con el encabezado del negocio en las filas 1 a 3. */
    protected XSSFSheet hoja(String nombre, Color pestana, int... anchos) {
        XSSFSheet hoja = libro.createSheet(nombre);
        hoja.setDisplayGridlines(false);
        hoja.setTabColor(new XSSFColor(rgb(pestana), null));
        for (int i = 0; i < anchos.length; i++) hoja.setColumnWidth(i, anchos[i] * 256);
        banda(hoja, 0, anchos.length, NEGOCIO, estilo(TINTA, Color.WHITE, true, 18, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 32);
        banda(hoja, 1, anchos.length, titulo + "  |  " + nombre, estilo(TINTA_MEDIA, Color.WHITE, true, 11, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 20);
        banda(hoja, 2, anchos.length, periodo + "  |  " + generado(), estilo(VERDE_SUAVE, TINTA, false, 10, HorizontalAlignment.LEFT, TEXTO_LIBRE, null), 18);
        hoja.setFitToPage(true);
        hoja.getPrintSetup().setPaperSize(PrintSetup.A4_PAPERSIZE);
        hoja.getPrintSetup().setFitHeight((short) 0);
        hoja.setHorizontallyCenter(true);
        hoja.getFooter().setLeft(NEGOCIO);
        hoja.getFooter().setRight("Página &P de &N");
        return hoja;
    }

    protected void tarjeta(XSSFSheet hoja, int fila, int columna, String titulo, Object valor, String formato, String detalle, Color fondo) {
        Color letra = fondo == VERDE_SUAVE || fondo == GRIS_SUAVE ? TINTA : Color.WHITE;
        poner(hoja, fila, columna, titulo, estilo(fondo, letra, false, 10, HorizontalAlignment.CENTER, TEXTO_LIBRE, null));
        poner(hoja, fila + 1, columna, valor, estilo(fondo, letra, true, 16, HorizontalAlignment.CENTER, formato, null));
        poner(hoja, fila + 2, columna, detalle, estilo(fondo, letra, false, 9, HorizontalAlignment.CENTER, TEXTO_LIBRE, null));
        hoja.getRow(fila + 1).setHeightInPoints(28);
    }

    protected void nota(XSSFSheet hoja, int fila, int columnas, String texto) {
        XSSFCellStyle estilo = estilo(GRIS_SUAVE, GRIS, false, 9, HorizontalAlignment.LEFT, TEXTO_LIBRE, null);
        estilo.setWrapText(true);
        for (int i = 0; i < columnas; i++) poner(hoja, fila, i, i == 0 ? texto : null, estilo);
        hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, columnas - 1));
        hoja.getRow(fila).setHeightInPoints(64);
    }

    private void banda(XSSFSheet hoja, int fila, int columnas, String texto, XSSFCellStyle estilo, float alto) {
        for (int i = 0; i < columnas; i++) poner(hoja, fila, i, i == 0 ? texto : null, estilo);
        hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, columnas - 1));
        hoja.getRow(fila).setHeightInPoints(alto);
    }

    protected int seccion(XSSFSheet hoja, int fila, int columnas, String titulo) {
        XSSFCellStyle estilo = estilo(Color.WHITE, TINTA, true, 13, HorizontalAlignment.LEFT, TEXTO_LIBRE, VERDE);
        for (int i = 0; i < columnas; i++) poner(hoja, fila, i, i == 0 ? titulo : null, estilo);
        hoja.getRow(fila).setHeightInPoints(22);
        return fila + 1;
    }

    /** total: textos, o fórmulas con {a} primera fila, {z} última y {t} la del total. Devuelve la fila libre que sigue. */
    protected int tabla(XSSFSheet hoja, int fila, String[] titulos, String[] formatos, List<Object[]> datos, String vacio, String... total) {
        int columnas = titulos.length;
        for (int i = 0; i < columnas; i++) {
            poner(hoja, fila, i, titulos[i], estilo(TINTA, Color.WHITE, true, 11, lado(formatos[i]), TEXTO_LIBRE, null));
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
                Object valor = datos.get(n)[i];
                poner(hoja, primera + n, i, valor, formatos[i].equals(ESTADO) && valor != null
                        ? estilo(tono(valor.toString()).fondo(), tono(valor.toString()).letra(), true, 11, HorizontalAlignment.CENTER, TEXTO_LIBRE, LINEA)
                        : dato(n % 2 == 1 ? GRIS_SUAVE : Color.WHITE, lado(formatos[i]), formatoDe(formatos[i], valor)));
            }
        }
        int filaTotal = primera + datos.size();
        if (total.length == 0) return filaTotal;
        for (int i = 0; i < columnas; i++) {
            XSSFCellStyle estilo = estilo(VERDE_SUAVE, TINTA, true, 11, i == 0 ? HorizontalAlignment.LEFT : lado(formatos[i]), i == 0 ? TEXTO_LIBRE : formatos[i], TINTA);
            boolean formula = total[i] != null && total[i].startsWith("=");
            poner(hoja, filaTotal, i, formula ? null : total[i], estilo);
            if (formula) {
                hoja.getRow(filaTotal).getCell(i).setCellFormula(total[i].substring(1).replace("{a}", "" + (primera + 1))
                        .replace("{z}", "" + filaTotal).replace("{t}", "" + (filaTotal + 1)));
            }
        }
        return filaTotal + 1;
    }

    protected static void poner(XSSFSheet hoja, int fila, int columna, Object valor, XSSFCellStyle estilo) {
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
        return formato.equals(CANTIDAD) && valor instanceof BigDecimal b && b.stripTrailingZeros().scale() <= 0 ? ENTERO : formato;
    }

    private static HorizontalAlignment lado(String formato) {
        if (formato.equals(ESTADO)) return HorizontalAlignment.CENTER;
        return formato.equals(TEXTO_LIBRE) || formato.contains("yyyy") ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT;
    }

    protected XSSFCellStyle dato(Color fondo, HorizontalAlignment lado, String formato) {
        return estilo(fondo, TEXTO, false, 11, lado, formato, LINEA);
    }

    /** Excel limita los estilos por libro: se reutiliza el que ya existe. */
    protected XSSFCellStyle estilo(Color fondo, Color letra, boolean negrita, int tamano, HorizontalAlignment lado, String formato, Color linea) {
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
            e.setWrapText(formato.equals(TEXTO_LIBRE) && linea == LINEA); // solo los datos: un título no debe partirse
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

    protected static byte[] rgb(Color c) {
        return new byte[]{(byte) c.getRed(), (byte) c.getGreen(), (byte) c.getBlue()};
    }
}
