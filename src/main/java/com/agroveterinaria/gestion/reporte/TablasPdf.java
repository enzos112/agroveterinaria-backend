package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.ReporteTablas.*;
import org.openpdf.text.Chunk;
import org.openpdf.text.Element;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Hoja A4 echada, porque las tablas tienen muchas columnas. */
public class TablasPdf extends PdfBase {

    private static final Color[] FRANJAS = {VERDE, MENTA, SOL, BOSQUE, MUSGO};
    private static final float RELLENO = 3.5f;
    private static final float LETRA_MAXIMA = 8.5f, LETRA_COMODA = 7, LETRA_MINIMA = 5.5f;

    private final ReporteTablas r;

    public TablasPdf(ReporteTablas reporte) {
        super(PageSize.A4.rotate(), reporte.titulo(), periodo(reporte.desde(), reporte.hasta()));
        this.r = reporte;
    }

    @Override
    protected void contenido() {
        float[] iguales = new float[r.tarjetas().size()];
        Arrays.fill(iguales, 1);
        PdfPTable tarjetas = tabla(iguales);
        for (int i = 0; i < iguales.length; i++) {
            Tarjeta t = r.tarjetas().get(i);
            tarjeta(tarjetas, t.titulo(), mostrar(t.valor(), t.formato()), t.detalle(), FRANJAS[i], TEXTO);
        }
        doc.add(tarjetas);
        r.secciones().forEach(this::seccion);
        if (r.notas() != null) nota(r.notas());
    }

    private void seccion(Seccion s) {
        float disponible = doc.right() - doc.left(), tamano = LETRA_MAXIMA;
        float[] minimos = anchos(s, tamano, true), completos = anchos(s, tamano, false);
        // Se achica un poco para que los nombres largos no ocupen muchas líneas, y más solo si las cifras no caben
        while (tamano > LETRA_COMODA && (suma(minimos) + suma(completos)) / 2 > disponible || tamano > LETRA_MINIMA && suma(minimos) > disponible) {
            tamano -= 0.5f;
            minimos = anchos(s, tamano, true);
            completos = anchos(s, tamano, false);
        }
        // Cada columna recibe lo que no puede partirse, y lo que sobra va a las que más texto tienen
        float falta = suma(completos) - suma(minimos), sobra = disponible - suma(minimos);
        for (int i = 0; i < minimos.length; i++) {
            minimos[i] = sobra < 0 ? minimos[i] * disponible / suma(minimos)
                    : sobra < falta ? minimos[i] + (completos[i] - minimos[i]) * sobra / falta
                    : completos[i] * disponible / suma(completos);
        }

        PdfPTable t = new PdfPTable(minimos.length);
        t.setTotalWidth(minimos);
        t.setLockedWidth(true);
        List<Columna> columnas = s.columnas();
        for (Columna c : columnas) t.addCell(ajustar(celda(c.titulo(), letra(tamano, true, Color.WHITE), BOSQUE, lado(c))));
        t.setHeaderRows(1);
        for (int n = 0; n < s.filas().size(); n++) {
            for (int i = 0; i < minimos.length; i++) {
                t.addCell(conLinea(dato(s.filas().get(n).get(i), columnas.get(i), tamano, n % 2 == 1 ? MARFIL : Color.WHITE)));
            }
        }
        float altura = 50;
        for (int i = 0; i < Math.min(4, t.size()); i++) altura += t.getRowHeight(i);
        seccion(s.titulo(), s.descripcion(), altura);
        if (s.filas().isEmpty() || s.total() == null) {
            cerrar(t, s.filas().isEmpty(), s.vacio(), 0);
            return;
        }
        for (int i = 0; i < minimos.length; i++) {
            Object valor = s.total().get(i);
            PdfPCell c = ajustar(celda(i == 0 ? "Total" : valor == null ? "" : mostrar(valor, columnas.get(i).formato()),
                    letra(tamano, true, BOSQUE), MENTA_SUAVE, i == 0 ? Element.ALIGN_LEFT : lado(columnas.get(i))));
            c.setBorder(Rectangle.TOP);
            c.setBorderWidthTop(1.2f);
            c.setBorderColorTop(BOSQUE);
            t.addCell(c);
        }
        doc.add(t);
    }

    private static PdfPCell dato(Object valor, Columna columna, float tamano, Color fondo) {
        String texto = mostrar(valor, columna.formato());
        boolean negativo = texto.startsWith("-") && texto.length() > 1 && lado(columna) == Element.ALIGN_RIGHT;
        if (columna.formato() != Formato.ESTADO || valor == null) {
            return ajustar(celda(texto, letra(tamano, false, negativo ? ROJO : TEXTO), fondo, lado(columna)));
        }
        Tono tono = tono(texto);
        Chunk sello = new Chunk(texto, letra(tamano, true, tono.letra()));
        sello.setBackground(tono.fondo(), 2, 1.5f, 2, 2);
        PdfPCell c = ajustar(celda("", letra(tamano, true, TEXTO), fondo, Element.ALIGN_CENTER));
        c.setPhrase(new Phrase(sello));
        return c;
    }

    private static PdfPCell ajustar(PdfPCell c) {
        c.setLeading(0, 1.15f);
        c.setPadding(RELLENO);
        c.setPaddingBottom(RELLENO + 1);
        return c;
    }

    /** minimo: solo el texto puede partirse, y entre palabras. */
    private static float[] anchos(Seccion s, float tamano, boolean minimo) {
        BaseFont normal = letra(tamano, false, TEXTO).getCalculatedBaseFont(false), negrita = letra(tamano, true, TEXTO).getCalculatedBaseFont(false);
        float[] anchos = new float[s.columnas().size()];
        for (int i = 0; i < anchos.length; i++) {
            int columna = i;
            Formato formato = s.columnas().get(i).formato();
            double titulo = ancho(s.columnas().get(i).titulo(), negrita, tamano, minimo);
            double total = s.total() == null || s.total().get(i) == null ? 0 : ancho(mostrar(s.total().get(i), i == 0 ? Formato.TEXTO : formato), negrita, tamano, false);
            double datos = s.filas().stream().mapToDouble(f -> ancho(mostrar(f.get(columna), formato), formato == Formato.ESTADO ? negrita : normal,
                    tamano, minimo && formato == Formato.TEXTO)).max().orElse(0);
            anchos[i] = (float) Math.max(titulo, Math.max(total, datos)) + 2 * RELLENO + 2;
        }
        return anchos;
    }

    private static double ancho(String texto, BaseFont fuente, float tamano, boolean porPalabra) {
        return porPalabra ? Arrays.stream(texto.split("\\s+")).mapToDouble(p -> fuente.getWidthPoint(p, tamano)).max().orElse(0)
                : fuente.getWidthPoint(texto, tamano);
    }

    private static float suma(float[] valores) {
        return (float) IntStream.range(0, valores.length).mapToDouble(i -> valores[i]).sum();
    }

    private static int lado(Columna c) {
        return switch (c.formato()) {
            case TEXTO, FECHA, FECHA_HORA -> Element.ALIGN_LEFT;
            case ESTADO -> Element.ALIGN_CENTER;
            default -> Element.ALIGN_RIGHT;
        };
    }
}
