package com.example.demo.controller;

import com.example.demo.service.ReportePdfService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class ReporteController {

    private final ReportePdfService reportePdfService;

    public ReporteController(ReportePdfService reportePdfService) {
        this.reportePdfService = reportePdfService;
    }

    @GetMapping("/reportes")
    public String vistaReportes() {
        return "reportes";
    }

    @GetMapping("/reportes/prueba/pdf")
    public ResponseEntity<byte[]> pdfPrueba(
            @RequestParam(name = "download", defaultValue = "false") boolean download) {

        List<String> columnas = List.of("Estado", "Cantidad");
        List<List<String>> filas = List.of(
                List.of("DISPONIBLE", "24"),
                List.of("PRESTADO", "5"),
                List.of("RETIRADO", "3")
        );

        byte[] pdfBytes = reportePdfService.generarPdfTabla(
                "Reporte de Prueba - Estado de Recursos",
                columnas,
                filas
        );

        String disposicion = download
                ? "attachment; filename=\"reporte-prueba.pdf\""
                : "inline; filename=\"reporte-prueba.pdf\"";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion)
                .body(pdfBytes);
    }
}
