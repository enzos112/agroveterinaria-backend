package com.agroveterinaria.gestion.controller;

import com.agroveterinaria.gestion.dto.response.PreciosCompraDTO;
import com.agroveterinaria.gestion.service.PreciosCompraService;
import com.agroveterinaria.gestion.reporte.Reporte;
import com.agroveterinaria.gestion.reporte.ReporteExcel;
import com.agroveterinaria.gestion.reporte.ReportePdf;
import com.agroveterinaria.gestion.reporte.ReporteTablas;
import com.agroveterinaria.gestion.reporte.TablasExcel;
import com.agroveterinaria.gestion.reporte.TablasPdf;
import com.agroveterinaria.gestion.service.ReporteService;
import com.agroveterinaria.gestion.service.ReporteTablasService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReporteService reporteService;
    private final ReporteTablasService tablasService;
    private final PreciosCompraService preciosService;

    @GetMapping
    public ResponseEntity<Reporte> ver(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return ResponseEntity.ok(reporteService.generar(desde, hasta));
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return archivo(new ReportePdf(reporteService.generar(desde, hasta)).generar(), MediaType.APPLICATION_PDF_VALUE, nombre("reporte", desde, hasta) + ".pdf");
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return archivo(new ReporteExcel(reporteService.generar(desde, hasta)).generar(), EXCEL, nombre("reporte", desde, hasta) + ".xlsx");
    }

    @GetMapping("/precios")
    public PreciosCompraDTO precios(@RequestParam Long varianteId, @RequestParam(required = false) Long proveedorId, @RequestParam(defaultValue = "12") int meses) {
        return preciosService.generar(varianteId, proveedorId, meses);
    }

    @GetMapping("/precios/pdf")
    public ResponseEntity<byte[]> pdfPrecios(@RequestParam Long varianteId, @RequestParam(required = false) Long proveedorId, @RequestParam(defaultValue = "12") int meses) {
        return archivo(new TablasPdf(preciosService.generar(varianteId, proveedorId, meses).tabla()).generar(), MediaType.APPLICATION_PDF_VALUE, "precios.pdf");
    }

    @GetMapping("/precios/excel")
    public ResponseEntity<byte[]> excelPrecios(@RequestParam Long varianteId, @RequestParam(required = false) Long proveedorId, @RequestParam(defaultValue = "12") int meses) {
        return archivo(new TablasExcel(preciosService.generar(varianteId, proveedorId, meses).tabla()).generar(), EXCEL, "precios.xlsx");
    }

    // El inventario y los clientes por cobrar son de hoy: no necesitan fechas
    @GetMapping("/tablas/{tipo}")
    public ResponseEntity<ReporteTablas> verTablas(@PathVariable String tipo, @RequestParam(required = false) LocalDate desde,
                                                   @RequestParam(required = false) LocalDate hasta) {
        return ResponseEntity.ok(tablasService.generar(tipo, desde, hasta));
    }

    @GetMapping("/tablas/{tipo}/pdf")
    public ResponseEntity<byte[]> pdfTablas(@PathVariable String tipo, @RequestParam(required = false) LocalDate desde,
                                            @RequestParam(required = false) LocalDate hasta) {
        ReporteTablas r = tablasService.generar(tipo, desde, hasta);
        return archivo(new TablasPdf(r).generar(), MediaType.APPLICATION_PDF_VALUE, nombre(tipo, r.desde(), r.hasta()) + ".pdf");
    }

    @GetMapping("/tablas/{tipo}/excel")
    public ResponseEntity<byte[]> excelTablas(@PathVariable String tipo, @RequestParam(required = false) LocalDate desde,
                                              @RequestParam(required = false) LocalDate hasta) {
        ReporteTablas r = tablasService.generar(tipo, desde, hasta);
        return archivo(new TablasExcel(r).generar(), EXCEL, nombre(tipo, r.desde(), r.hasta()) + ".xlsx");
    }

    private static String nombre(String tipo, LocalDate desde, LocalDate hasta) {
        return tipo + "_" + (desde == null ? LocalDate.now() : desde + "_a_" + hasta);
    }

    static ResponseEntity<byte[]> archivo(byte[] contenido, String tipo, String nombre) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                .contentType(MediaType.parseMediaType(tipo)).body(contenido);
    }
}
