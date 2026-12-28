package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.OrdenCompra.Estado;
import org.openpdf.text.PageSize;
import org.openpdf.text.pdf.PdfPTable;

import java.time.LocalDate;
import java.util.List;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** La hoja que se le manda al proveedor: la cotización pregunta por cantidades, sin precios; la orden de compra ya los lleva. */
public class OrdenPdf extends PdfBase {

    private final OrdenCompraDTO orden;

    public OrdenPdf(OrdenCompraDTO orden) {
        super(PageSize.A4, (orden.fechaConfirmacion() == null ? "Cotización N.º " : "Orden de compra N.º ") + orden.id(),
                periodo(fecha(orden), fecha(orden)));
        this.orden = orden;
    }

    private static LocalDate fecha(OrdenCompraDTO orden) {
        return orden.fechaConfirmacion() == null ? orden.fecha() : orden.fechaConfirmacion();
    }

    @Override
    protected void contenido() {
        boolean confirmada = orden.fechaConfirmacion() != null;
        // Lo que el proveedor dijo que no tiene ya no se le pide
        List<OrdenCompraDTO.Linea> lineas = orden.detalles().stream().filter(l -> !confirmada || l.cantidadConfirmada().signum() > 0).toList();

        PdfPTable datos = tabla(2, 1);
        tarjeta(datos, "Proveedor", orden.proveedor(), orden.ruc() == null ? " " : (orden.ruc().length() == 8 ? "DNI " : "RUC ") + orden.ruc(), TEXTO);
        tarjeta(datos, "Productos", String.valueOf(lineas.size()), switch (orden.estado()) {
            case PENDIENTE -> "Por confirmar";
            case CONFIRMADA -> "Cantidades confirmadas";
            case RECIBIDA -> "Orden recibida";
            case ANULADA -> confirmada ? "ORDEN ANULADA" : "COTIZACIÓN ANULADA";
        }, orden.estado() == Estado.ANULADA ? ROJO : TEXTO);
        doc.add(datos);

        seccion(confirmada ? "Productos confirmados" : "Productos que cotizamos", confirmada ? "Cantidades y precios acordados con el proveedor."
                : "Por favor, dinos qué cantidad tienes de cada uno y a qué precio.", 90);
        PdfPTable t = confirmada ? tabla(0.6f, 4, 2, 1.2f, 1.5f, 1.7f) : tabla(0.6f, 5, 2.4f, 1.4f);
        if (confirmada) titulos(t, 3, "N.º", "Producto", "Presentación", "Cantidad", "P. unitario", "Total");
        else titulos(t, 3, "N.º", "Producto", "Presentación", "Cantidad");
        for (int i = 0; i < lineas.size(); i++) {
            var l = lineas.get(i);
            String numero = String.valueOf(i + 1), presentacion = l.presentacion() == null ? "" : l.presentacion();
            if (confirmada) fila(t, i, 3, numero, l.producto(), presentacion, cantidad(l.cantidadConfirmada()), soles(l.costoUnitario()), soles(l.subtotal()));
            else fila(t, i, 3, numero, l.producto(), presentacion, cantidad(l.cantidad()));
        }
        if (confirmada) cerrar(t, false, "", 3, "", "Total", "", "", "", soles(orden.total()));
        else doc.add(t);
        if (orden.nota() != null) nota("Nota: " + orden.nota());
    }
}
