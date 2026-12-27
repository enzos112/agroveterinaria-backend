package com.agroveterinaria.gestion.reporte;

import org.openpdf.text.*;
import org.openpdf.text.Font;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Encabezado, tarjetas, tablas y pie que comparten todos los PDF. */
abstract class PdfBase extends PdfPageEventHelper {

    private static final float MARGEN = 36;

    private final String titulo;
    private final String periodo;
    protected final Document doc;
    protected PdfWriter writer;
    private PdfTemplate totalPaginas;

    protected PdfBase(Rectangle hoja, String titulo, String periodo) {
        this.doc = new Document(hoja, MARGEN, MARGEN, 34, 50);
        this.titulo = titulo;
        this.periodo = periodo;
    }

    protected abstract void contenido();

    public byte[] generar() {
        var salida = new ByteArrayOutputStream();
        writer = PdfWriter.getInstance(doc, salida);
        writer.setPageEvent(this);
        doc.addTitle(titulo);
        doc.addAuthor(NEGOCIO);
        doc.open();
        encabezado();
        contenido();
        doc.close();
        return salida.toByteArray();
    }

    // ---------- piezas ----------

    private void encabezado() {
        PdfPTable t = tabla(3, 2);
        PdfPCell izquierda = celdaLibre(BOSQUE, 16);
        izquierda.addElement(new Paragraph(NEGOCIO, letra(18, true, Color.WHITE)));
        izquierda.addElement(new Paragraph(CONTACTO, letra(9, false, MENTA_SUAVE)));
        t.addCell(izquierda);
        PdfPCell derecha = celdaLibre(BOSQUE, 16);
        derecha.addElement(alinear(new Paragraph(titulo, letra(11, true, SOL)), Element.ALIGN_RIGHT));
        derecha.addElement(alinear(new Paragraph(generado(), letra(8, false, MENTA_SUAVE)), Element.ALIGN_RIGHT));
        t.addCell(derecha);
        PdfPCell fechas = celda(periodo, letra(11, true, BOSQUE), SOL, Element.ALIGN_LEFT);
        fechas.setColspan(2);
        fechas.setPadding(7);
        fechas.setPaddingLeft(16);
        t.addCell(fechas);
        t.setSpacingAfter(12);
        doc.add(t);
    }

    protected static void tarjeta(PdfPTable t, String titulo, String valor, String detalle, Color franja, Color colorValor) {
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
        c.addElement(new Paragraph(valor, letra(14, true, colorValor)));
        c.addElement(new Paragraph(detalle, letra(8, false, GRIS)));
        t.addCell(c);
    }

    protected void nota(String texto) {
        PdfPTable t = tabla(1);
        PdfPCell c = celda(texto, letra(8.5f, false, GRIS), MARFIL, Element.ALIGN_LEFT);
        c.setPadding(9);
        c.setLeading(0, 1.15f);
        c.setBorder(Rectangle.LEFT);
        c.setBorderWidthLeft(4);
        c.setBorderColorLeft(SOL);
        t.addCell(c);
        t.setSpacingBefore(16);
        t.setKeepTogether(true);
        doc.add(t);
    }

    /** espacio: puntos que deben quedar libres para que el título no se separe de su tabla. */
    protected void seccion(String titulo, String explicacion, float espacio) {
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
    protected static void titulos(PdfPTable t, int textos, String... titulos) {
        for (int i = 0; i < titulos.length; i++) t.addCell(celda(titulos[i], letra(8.5f, true, Color.WHITE), BOSQUE, lado(i, textos)));
        t.setHeaderRows(1);
    }

    protected static void fila(PdfPTable t, int numero, int textos, String... valores) {
        for (int i = 0; i < valores.length; i++) {
            Color color = valores[i].startsWith("-") && valores[i].length() > 1 ? ROJO : TEXTO;
            t.addCell(conLinea(celda(valores[i], letra(9, false, color), numero % 2 == 1 ? MARFIL : Color.WHITE, lado(i, textos))));
        }
    }

    protected void cerrar(PdfPTable t, boolean vacia, String mensaje, int textos, String... total) {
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

    protected static int lado(int columna, int textos) {
        return columna < textos ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT;
    }

    protected static PdfPTable tabla(float... anchos) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        return t;
    }

    protected static PdfPCell celda(String texto, Font letra, Color fondo, int lado) {
        PdfPCell c = new PdfPCell(new Phrase(texto, letra));
        c.setBackgroundColor(fondo);
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(lado);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(5);
        c.setPaddingBottom(6);
        return c;
    }

    protected static PdfPCell celdaLibre(Color fondo, float relleno) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(fondo);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(relleno);
        c.setPaddingTop(relleno / 2);
        return c;
    }

    protected static PdfPCell conLinea(PdfPCell c) {
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderWidthBottom(0.5f);
        c.setBorderColorBottom(LINEA);
        return c;
    }

    private static Paragraph alinear(Paragraph p, int lado) {
        p.setAlignment(lado);
        return p;
    }

    protected static Font letra(float tamano, boolean negrita, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, BaseFont.WINANSI, false, tamano, negrita ? Font.BOLD : Font.NORMAL, color);
    }

    protected static void texto(PdfContentByte lienzo, BaseFont fuente, int lado, String texto, float x, float y) {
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
        texto(c, fuente, Element.ALIGN_LEFT, NEGOCIO + "  |  " + periodo, d.left(), 24);
        texto(c, fuente, Element.ALIGN_RIGHT, "Página " + w.getPageNumber() + " de ", d.right() - 10, 24);
        c.addTemplate(totalPaginas, d.right() - 10, 24);
    }

    @Override
    public void onCloseDocument(PdfWriter w, Document d) {
        // En este punto el número ya avanzó a la página siguiente
        texto(totalPaginas, letra(7, false, GRIS).getCalculatedBaseFont(false), Element.ALIGN_LEFT, String.valueOf(w.getPageNumber() - 1), 0, 0);
    }
}
