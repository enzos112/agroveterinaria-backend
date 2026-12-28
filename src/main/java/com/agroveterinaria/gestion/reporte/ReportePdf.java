package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.reporte.Reporte.*;
import org.openpdf.text.*;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.*;

import java.awt.Color;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** Hoja A4 con encabezado, tarjetas, gráfico y tablas por secciones. */
public class ReportePdf extends PdfBase {

    private static final int TOP = 10;

    private final Reporte r;

    public ReportePdf(Reporte reporte) {
        super(PageSize.A4, TITULO, periodo(reporte.desde(), reporte.hasta()));
        this.r = reporte;
    }

    @Override
    protected void contenido() {
        tarjetas();
        estadoDeGanancias();
        ventasPorPeriodo();
        productos("Productos más vendidos", "Los " + TOP + " primeros, por lo que vendiste en soles.", r.productos());
        productos("Productos que más ganancia dejan", "Los " + TOP + " primeros, por ganancia: ventas menos costo.",
                r.productos().stream().sorted(Comparator.comparing(ProductoVendido::ganancia).reversed()).toList());
        menosVendidos();
        categorias();
        nota(notas(r.resumen().costosAproximados()));
    }

    // ---------- secciones ----------

    private void tarjetas() {
        Resumen s = r.resumen();
        boolean pierde = s.gananciaNeta().signum() < 0;
        PdfPTable t = tabla(1, 1, 1, 1);
        tarjeta(t, "Vendiste", soles(s.ventas()), s.cantidadVentas() + (s.cantidadVentas() == 1 ? " venta" : " ventas") + ", con " + soles(s.descuentos()) + " de descuento", TEXTO);
        tarjeta(t, "Ganancia bruta", soles(s.gananciaBruta()), porcentaje(s.margen()) + " de lo vendido", TEXTO);
        tarjeta(t, "Gastos y fletes", soles(s.gastos().add(s.fletes())), r.gastos().size() + (r.gastos().size() == 1 ? " gasto" : " gastos"), TEXTO);
        tarjeta(t, nombreNeta(r), soles(s.gananciaNeta()), "Después de costos y gastos", pierde ? ROJO : VERDE);
        t.setSpacingAfter(6);
        doc.add(t);
    }

    private void estadoDeGanancias() {
        Resumen s = r.resumen();
        seccion("Cómo se forma tu ganancia", "De lo que vendiste a lo que te queda.", 170);
        PdfPTable t = tabla(4, 1.3f);
        renglon(t, "Ventas", s.ventas(), Color.WHITE, TEXTO, false);
        renglon(t, "Menos: costo de lo vendido", s.costo().negate(), Color.WHITE, TEXTO, false);
        renglon(t, "Ganancia bruta", s.gananciaBruta(), AZUL_SUAVE, TINTA, true);
        renglon(t, "Menos: gastos", s.gastos().negate(), Color.WHITE, TEXTO, false);
        renglon(t, "Menos: fletes de compras", s.fletes().negate(), Color.WHITE, TEXTO, false);
        renglon(t, nombreNeta(r), s.gananciaNeta(), s.gananciaNeta().signum() < 0 ? ROJO_SUAVE : VERDE_SUAVE, s.gananciaNeta().signum() < 0 ? ROJO : VERDE, true);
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
                g.setColorFill(AZUL);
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

    private void menosVendidos() {
        List<PocoVendido> lista = r.menosVendidos().stream().limit(TOP).toList();
        seccion("Productos que menos se venden", "Los " + TOP + " primeros de los que tienes en la tienda. Conviene darles movimiento.", 90 + 24 * lista.size());
        PdfPTable t = tabla(0.5f, 3.6f, 1.3f, 2, 1.4f, 1.5f);
        titulos(t, 2, "N.º", "Producto", "Vendido", "Te queda", "Te costó", "Última venta");
        for (int i = 0; i < lista.size(); i++) {
            PocoVendido p = lista.get(i);
            fila(t, i, 2, String.valueOf(i + 1), p.nombre(), soles(p.ventas()), cantidad(p.stock()) + " " + p.unidad(), soles(p.valor()),
                    p.ultimaVenta() == null ? "Nunca" : fecha(p.ultimaVenta().toLocalDate(), false));
        }
        cerrar(t, lista.isEmpty(), "No hay productos con stock.", 2);
    }

    private void categorias() {
        seccion("Ventas por categoría", "Qué tipo de producto te deja más.", 90);
        PdfPTable t = tabla(3, 1.4f, 1.4f, 1.2f);
        titulos(t, 1, "Categoría", "Vendido", "Ganancia", "Parte del total");
        BigDecimal total = r.resumen().ventas();
        for (int i = 0; i < r.ventasPorCategoria().size(); i++) {
            VentaCategoria c = r.ventasPorCategoria().get(i);
            fila(t, i, 1, c.categoria(), soles(c.ventas()), soles(c.ganancia()),
                    total.signum() == 0 ? "-" : porcentaje(c.ventas().divide(total, 4, java.math.RoundingMode.HALF_UP)));
        }
        cerrar(t, r.ventasPorCategoria().isEmpty(), "No hubo ventas en estas fechas.", 1, "Total", soles(total), soles(r.resumen().gananciaBruta()), "100.0%");
    }
}
