package com.agroveterinaria.gestion.reporte;

import com.agroveterinaria.gestion.dto.response.OrdenCompraDTO;
import com.agroveterinaria.gestion.model.OrdenCompra.Estado;
import org.openpdf.text.PageSize;
import org.openpdf.text.pdf.PdfPTable;

import java.math.BigDecimal;
import java.util.List;

import static com.agroveterinaria.gestion.reporte.Estilo.*;

/** La hoja que se le manda al proveedor: qué se pide y cuánto, sin precios. */
public class OrdenPdf extends PdfBase {

    private final OrdenCompraDTO orden;

    public OrdenPdf(OrdenCompraDTO orden) {
        super(PageSize.A4, "Orden de compra N.º " + orden.id(), periodo(orden.fecha(), orden.fecha()));
        this.orden = orden;
    }

    @Override
    protected void contenido() {
        boolean confirmada = orden.estado() == Estado.CONFIRMADA || orden.estado() == Estado.RECIBIDA;
        // Lo que el proveedor dijo que no tiene ya no se le pide
        List<OrdenCompraDTO.Linea> lineas = orden.detalles().stream().filter(l -> !confirmada || l.cantidadConfirmada().signum() > 0).toList();

        PdfPTable datos = tabla(2, 1);
        tarjeta(datos, "Proveedor", orden.proveedor(), orden.ruc() == null ? " " : (orden.ruc().length() == 8 ? "DNI " : "RUC ") + orden.ruc(), TEXTO);
        tarjeta(datos, "Productos", String.valueOf(lineas.size()), switch (orden.estado()) {
            case PENDIENTE -> "Por confirmar";
            case CONFIRMADA -> "Cantidades confirmadas";
            case RECIBIDA -> "Orden recibida";
            case ANULADA -> "ORDEN ANULADA";
        }, orden.estado() == Estado.ANULADA ? ROJO : TEXTO);
        doc.add(datos);

        seccion(confirmada ? "Productos confirmados" : "Productos que pedimos", confirmada ? "Cantidades acordadas con el proveedor."
                : "Por favor, confírmanos qué cantidad tienes de cada uno.", 90);
        PdfPTable t = tabla(0.6f, 5, 2.4f, 1.4f);
        titulos(t, 3, "N.º", "Producto", "Presentación", "Cantidad");
        for (int i = 0; i < lineas.size(); i++) {
            var l = lineas.get(i);
            BigDecimal cuanto = confirmada ? l.cantidadConfirmada() : l.cantidad();
            fila(t, i, 3, String.valueOf(i + 1), l.producto(), l.presentacion() == null ? "" : l.presentacion(), cantidad(cuanto));
        }
        doc.add(t);
        if (orden.nota() != null) nota("Nota: " + orden.nota());
    }
}
