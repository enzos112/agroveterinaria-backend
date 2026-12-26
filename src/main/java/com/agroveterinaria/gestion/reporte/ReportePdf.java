package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.Reporte.*;
import org.openpdf.text.*;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Hoja A4 con encabezado, tarjetas, gráfico y tablas por secciones. */
public class ReportePdf extends PdfPageEventHelper {

    private static final int TOP = 10;
    private static final float MARGEN = 36;

    private final Reporte r;
    private final Document doc = new Document(PageSize.A4, MARGEN, MARGEN, 34, 50);
    private PdfWriter writer;
    private PdfTemplate totalPaginas;

    public ReportePdf(Reporte reporte) {
        this.r = reporte;
    }

    public byte[] generar() {
        var salida = new ByteArrayOutputStream();
        writer = PdfWriter.getInstance(doc, salida);
        writer.setPageEvent(this);
        doc.addTitle(TITULO);
        doc.addAuthor(NEGOCIO);
        doc.open();
        encabezado();
        tarjetas();
        estadoDeGanancias();
        ventasPorPeriodo();
        productos("Productos más vendidos", "Los " + TOP + " primeros, por lo que vendiste en soles.", r.productos());
        productos("Productos que más ganancia dejan", "Los " + TOP + " primeros, por ganancia: ventas menos costo.",
                r.productos().stream().sorted(Comparator.comparing(ProductoVendido::ganancia).reversed()).toList());
        gastos();
        nota();
        doc.close();
        return salida.toByteArray();
    }

    // ---------- secciones ----------

    private void encabezado() {
        PdfPTable t = tabla(3, 2);
        PdfPCell izquierda = celdaLibre(BOSQUE, 16);
        izquierda.addElement(new Paragraph(NEGOCIO, letra(18, true, Color.WHITE)));
        izquierda.addElement(new Paragraph(CONTACTO, letra(9, false, MENTA_SUAVE)));
        t.addCell(izquierda);
        PdfPCell derecha = celdaLibre(BOSQUE, 16);
        derecha.addElement(alinear(new Paragraph(TITULO, letra(11, true, SOL)), Element.ALIGN_RIGHT));
        derecha.addElement(alinear(new Paragraph(generado(), letra(8, false, MENTA_SUAVE)), Element.ALIGN_RIGHT));
        t.addCell(derecha);
        PdfPCell periodo = celda(periodo(r), letra(11, true, BOSQUE), SOL, Element.ALIGN_LEFT);
        periodo.setColspan(2);
        periodo.setPadding(7);
        periodo.setPaddingLeft(16);
        t.addCell(periodo);
        t.setSpacingAfter(12);
        doc.add(t);
    }

    private void tarjetas() {
        Resumen s = r.resumen();
        boolean pierde = s.gananciaNeta().signum() < 0;
        PdfPTable t = tabla(1, 1, 1, 1);
        tarjeta(t, "Vendiste", s.ventas(), s.cantidadVentas() + (s.cantidadVentas() == 1 ? " venta" : " ventas"), VERDE, TEXTO);
        tarjeta(t, "Ganancia bruta", s.gananciaBruta(), porcentaje(s.margen()) + " de lo vendido", MENTA, TEXTO);
        tarjeta(t, "Gastos y fletes", s.gastos().add(s.fletes()), r.gastos().size() + (r.gastos().size() == 1 ? " gasto" : " gastos"), SOL, TEXTO);
        tarjeta(t, nombreNeta(r), s.gananciaNeta(), "Después de costos y gastos", pierde ? ROJO : BOSQUE, pierde ? ROJO : VERDE);
        t.setSpacingAfter(6);
        doc.add(t);
    }

    private static void tarjeta(PdfPTable t, String titulo, BigDecimal monto, String detalle, Color franja, Color colorMonto) {
        PdfPCell c = celdaLibre(MARFIL, 9);
        c.setUseVariableBorders(true);
        c.setBorder(Rectangle.TOP | Rectangle.LEFT | Rectangle.RIGHT);
        c.setBorderWidthTop(4);
        c.setBorderColorTop(franja);
        c.setBorderWidthLeft(3);
        c.setBorderWidthRight(3);
        c.setBorderColorLeft(Color.WHITE);
        c.setBorderColorRight(Color.WHITE);
        c.addElement(new Paragraph(titulo, letra(8.5f, false, GRIS)));
        c.addElement(new Paragraph(soles(monto), letra(14, true, colorMonto)));
        c.addElement(new Paragraph(detalle, letra(8, false, GRIS)));
        t.addCell(c);
    }

    private void estadoDeGanancias() {
        Resumen s = r.resumen();
        seccion("Cómo se forma tu ganancia", "De lo que vendiste a lo que te queda.", 170);
        PdfPTable t = tabla(4, 1.3f);
        renglon(t, "Ventas", s.ventas(), Color.WHITE, TEXTO, false);
        renglon(t, "Menos: costo de lo vendido", s.costo().negate(), Color.WHITE, TEXTO, false);
        renglon(t, "Ganancia bruta", s.gananciaBruta(), MENTA_SUAVE, BOSQUE, true);
        renglon(t, "Menos: gastos", s.gastos().negate(), Color.WHITE, TEXTO, false);
        renglon(t, "Menos: fletes de compras", s.fletes().negate(), Color.WHITE, TEXTO, false);
        renglon(t, nombreNeta(r), s.gananciaNeta(), s.gananciaNeta().signum() < 0 ? ROJO : BOSQUE, Color.WHITE, true);
        doc.add(t);
    }

    private static void renglon(PdfPTable t, String texto, BigDecimal monto, Color fondo, Color color, boolean negrita) {
        t.addCell(conLinea(celda(texto, letra(10, negrita, color), fondo, Element.ALIGN_LEFT)));
        t.addCell(conLinea(celda(soles(monto), letra(10, negrita, color), fondo, Element.ALIGN_RIGHT)));
    }

    private void ventasPorPeriodo() {
        seccion(r.porMes() ? "Ventas por mes" : "Ventas por día",
                r.porMes() ? "Cuánto vendiste cada mes." : "La tabla muestra solo los días con ventas.", r.periodos().size() > 1 ? 240 : 100);
        if (r.periodos().size() > 1 && r.resumen().ventas().signum() > 0) doc.add(grafico());
        List<Periodo> conVentas = r.periodos().stream().filter(p -> p.cantidadVentas() > 0).toList();
        PdfPTable t = tabla(2.4f, 1, 1.4f, 1.4f, 1.4f);
        titulos(t, 1, r.porMes() ? "Mes" : "Día", "Ventas", "Vendido", "Costo", "Ganancia");
        for (int i = 0; i < conVentas.size(); i++) {
            Periodo p = conVentas.get(i);
            fila(t, i, 1, fecha(p.fecha(), r.porMes()), String.valueOf(p.cantidadVentas()), soles(p.ventas()), soles(p.costo()), soles(p.ganancia()));
        }
        Resumen s = r.resumen();
        cerrar(t, conVentas.isEmpty(), "No hubo ventas en estas fechas.", 1,
                "Total", String.valueOf(s.cantidadVentas()), soles(s.ventas()), soles(s.costo()), soles(s.gananciaBruta()));
    }

    /** Barras desde cero, una por día o mes. */
    private Image grafico() {
        float ancho = doc.right() - doc.left(), alto = 130, izquierda = 52, abajo = 18, altoBarras = alto - abajo - 8;
        PdfTemplate g = writer.getDirectContent().createTemplate(ancho, alto);
        BaseFont fuente = letra(7, false, GRIS).getCalculatedBaseFont(false);
        double mayor = r.periodos().stream().mapToDouble(p -> p.ventas().doubleValue()).max().orElse(1);
        double paso = pasoRedondo(mayor / 4);
        double tope = Math.ceil(mayor / paso) * paso;

        for (double valor = 0; valor <= tope + paso / 2; valor += paso) {
            float y = abajo + (float) (valor / tope * altoBarras);
            g.setColorStroke(valor == 0 ? GRIS : LINEA);
            g.setLineWidth(0.5f);
            g.moveTo(izquierda, y);
            g.lineTo(ancho, y);
            g.stroke();
            texto(g, fuente, Element.ALIGN_RIGHT, "S/ " + numero(paso < 1 ? "#,##0.00" : "#,##0", BigDecimal.valueOf(valor)), izquierda - 5, y - 2.5f);
        }

        int n = r.periodos().size();
        float espacio = (ancho - izquierda) / n, barra = Math.min(26, espacio * 0.7f);
        int cadaCuantas = (int) Math.ceil(n * 30f / (ancho - izquierda));
        for (int i = 0; i < n; i++) {
            Periodo p = r.periodos().get(i);
            float x = izquierda + espacio * i + espacio / 2;
            if (p.ventas().signum() > 0) {
                g.setColorFill(VERDE);
                g.rectangle(x - barra / 2, abajo, barra, (float) (p.ventas().doubleValue() / tope * altoBarras));
                g.fill();
            }
            if (i % cadaCuantas == 0) texto(g, fuente, Element.ALIGN_CENTER, fechaCorta(p.fecha(), r.porMes()), x, 6);
        }
        Image imagen = Image.getInstance(g);
        imagen.setSpacingAfter(8);
        return imagen;
    }

    /** 1, 2 o 5 por una potencia de 10: marcas fáciles de leer. */
    static double pasoRedondo(double minimo) {
        double potencia = Math.pow(10, Math.floor(Math.log10(minimo)));
        double base = minimo / potencia;
        return (base <= 1 ? 1 : base <= 2 ? 2 : base <= 5 ? 5 : 10) * potencia;
    }

    private void productos(String titulo, String explicacion, List<ProductoVendido> productos) {
        seccion(titulo, explicacion, 90 + 24 * Math.min(TOP, productos.size()));
        PdfPTable t = tabla(0.5f, 3.6f, 1.1f, 1.4f, 1.4f, 1.4f, 1);
        titulos(t, 2, "N.º", "Producto", "Cantidad", "Vendido", "Costo", "Ganancia", "Margen");
        for (int i = 0; i < Math.min(TOP, productos.size()); i++) {
            ProductoVendido p = productos.get(i);
            fila(t, i, 2, String.valueOf(i + 1), p.nombre(), cantidad(p.cantidad()), soles(p.ventas()), soles(p.costo()), soles(p.ganancia()), porcentaje(p.margen()));
        }
        cerrar(t, productos.isEmpty(), "No hubo ventas en estas fechas.", 2);
    }

    private void gastos() {
        seccion("Gastos por categoría", "El detalle de cada gasto está en el Excel.", 90);
        PdfPTable t = tabla(3, 1, 1.4f, 1.2f);
        titulos(t, 1, "Categoría", "Gastos", "Monto", "Parte del total");
        BigDecimal total = r.resumen().gastos();
        for (int i = 0; i < r.gastosPorCategoria().size(); i++) {
            GastoCategoria g = r.gastosPorCategoria().get(i);
            fila(t, i, 1, categoria(g.categoria()), String.valueOf(g.cantidad()), soles(g.monto()),
                    total.signum() == 0 ? "-" : porcentaje(g.monto().divide(total, 4, java.math.RoundingMode.HALF_UP)));
        }
        cerrar(t, r.gastos().isEmpty(), "No hubo gastos en estas fechas.", 1, "Total", String.valueOf(r.gastos().size()), soles(total), "100.0%");
    }

    private void nota() {
        PdfPTable t = tabla(1);
        PdfPCell c = celda(notas(r), letra(8.5f, false, GRIS), MARFIL, Element.ALIGN_LEFT);
        c.setPadding(9);
        c.setBorder(Rectangle.LEFT);
        c.setBorderWidthLeft(4);
        c.setBorderColorLeft(SOL);
        t.addCell(c);
        t.setSpacingBefore(16);
        t.setKeepTogether(true);
        doc.add(t);
    }

    // ---------- piezas ----------

    /** espacio: puntos que deben quedar libres para que el título no se separe de su tabla. */
    private void seccion(String titulo, String explicacion, float espacio) {
        if (writer.getVerticalPosition(true) - doc.bottom() < espacio) doc.newPage();
        PdfPTable t = tabla(1);
        PdfPCell c = celdaLibre(Color.WHITE, 0);
        c.setPaddingBottom(5);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderWidthBottom(1.5f);
        c.setBorderColorBottom(VERDE);
        c.addElement(new Paragraph(titulo, letra(13, true, BOSQUE)));
        c.addElement(new Paragraph(explicacion, letra(8.5f, false, GRIS)));
        t.addCell(c);
        t.setSpacingBefore(14);
        t.setSpacingAfter(7);
        doc.add(t);
    }

    /** textos: cuántas columnas, desde la primera, se alinean a la izquierda. */
    private static void titulos(PdfPTable t, int textos, String... titulos) {
        for (int i = 0; i < titulos.length; i++) t.addCell(celda(titulos[i], letra(8.5f, true, Color.WHITE), BOSQUE, lado(i, textos)));
        t.setHeaderRows(1);
    }

    private static void fila(PdfPTable t, int numero, int textos, String... valores) {
        for (int i = 0; i < valores.length; i++) {
            Color color = valores[i].startsWith("-") && valores[i].length() > 1 ? ROJO : TEXTO;
            t.addCell(conLinea(celda(valores[i], letra(9, false, color), numero % 2 == 1 ? MARFIL : Color.WHITE, lado(i, textos))));
        }
    }

    private void cerrar(PdfPTable t, boolean vacia, String mensaje, int textos, String... total) {
        if (vacia) {
            PdfPCell c = conLinea(celda(mensaje, letra(9, false, GRIS), Color.WHITE, Element.ALIGN_CENTER));
            c.setColspan(t.getNumberOfColumns());
            c.setPadding(12);
            t.addCell(c);
        } else {
            for (int i = 0; i < total.length; i++) {
                PdfPCell c = celda(total[i], letra(9, true, BOSQUE), MENTA_SUAVE, lado(i, textos));
                c.setBorder(Rectangle.TOP);
                c.setBorderWidthTop(1.2f);
                c.setBorderColorTop(BOSQUE);
                t.addCell(c);
            }
        }
        doc.add(t);
    }

    private static int lado(int columna, int textos) {
        return columna < textos ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT;
    }

    private static PdfPTable tabla(float... anchos) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        return t;
    }

    private static PdfPCell celda(String texto, Font letra, Color fondo, int lado) {
        PdfPCell c = new PdfPCell(new Phrase(texto, letra));
        c.setBackgroundColor(fondo);
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(lado);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(5);
        c.setPaddingBottom(6);
        return c;
    }

    private static PdfPCell celdaLibre(Color fondo, float relleno) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(fondo);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(relleno);
        c.setPaddingTop(relleno / 2);
        return c;
    }

    private static PdfPCell conLinea(PdfPCell c) {
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderWidthBottom(0.5f);
        c.setBorderColorBottom(LINEA);
        return c;
    }

    private static Paragraph alinear(Paragraph p, int lado) {
        p.setAlignment(lado);
        return p;
    }

    private static Font letra(float tamano, boolean negrita, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, BaseFont.WINANSI, false, tamano, negrita ? Font.BOLD : Font.NORMAL, color);
    }

    private static void texto(PdfContentByte lienzo, BaseFont fuente, int lado, String texto, float x, float y) {
        lienzo.beginText();
        lienzo.setFontAndSize(fuente, 7);
        lienzo.setColorFill(GRIS);
        lienzo.showTextAligned(lado, texto, x, y, 0);
        lienzo.endText();
    }

    // ---------- en cada página ----------

    @Override
    public void onOpenDocument(PdfWriter w, Document d) {
        totalPaginas = w.getDirectContent().createTemplate(20, 10);
    }

    @Override
    public void onEndPage(PdfWriter w, Document d) {
        PdfContentByte c = w.getDirectContent();
        c.setColorFill(VERDE);
        c.rectangle(0, d.getPageSize().getHeight() - 8, d.getPageSize().getWidth(), 8);
        c.fill();
        c.setColorStroke(MENTA);
        c.setLineWidth(0.8f);
        c.moveTo(d.left(), 36);
        c.lineTo(d.right(), 36);
        c.stroke();
        BaseFont fuente = letra(7, false, GRIS).getCalculatedBaseFont(false);
        texto(c, fuente, Element.ALIGN_LEFT, NEGOCIO + "  |  " + periodo(r), d.left(), 24);
        texto(c, fuente, Element.ALIGN_RIGHT, "Página " + w.getPageNumber() + " de ", d.right() - 10, 24);
        c.addTemplate(totalPaginas, d.right() - 10, 24);
    }

    @Override
    public void onCloseDocument(PdfWriter w, Document d) {
        // En este punto el número ya avanzó a la página siguiente
        texto(totalPaginas, letra(7, false, GRIS).getCalculatedBaseFont(false), Element.ALIGN_LEFT, String.valueOf(w.getPageNumber() - 1), 0, 0);
    }
}
