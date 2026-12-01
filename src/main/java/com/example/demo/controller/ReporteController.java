package com.example.demo.controller;

import com.example.demo.service.ReportePdfService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@Controller
public class ReporteController {

    private final ReportePdfService reportePdfService;
    private final JdbcTemplate jdbcTemplate;

    public ReporteController(ReportePdfService reportePdfService, JdbcTemplate jdbcTemplate) {
        this.reportePdfService = reportePdfService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/reportes")
    public String vistaReportes() {
        return "reportes";
    }

    @GetMapping("/reportes/pdf")
    public ResponseEntity<byte[]> generarReportePdf(
            @RequestParam(name = "codigo", defaultValue = "basico-01") String codigo,
            @RequestParam(name = "download", defaultValue = "false") boolean download) {

        String titulo = "Básico 01 - Cantidad de Recursos por Estado";
        List<String> columnas = List.of("Estado", "Total Recursos");

        String sql = """
                SELECT NVL(ESTADO, 'SIN ESTADO') AS ESTADO, COUNT(*) AS TOTAL
                FROM RECURSOS
                GROUP BY NVL(ESTADO, 'SIN ESTADO')
                ORDER BY TOTAL DESC
                """;

        List> rows = jdbcTemplate.queryForList(sql);

        List<List<String>> filas = rows.stream()
                .map(r -> List.of(
                        String.valueOf(r.get("ESTADO")),
                        String.valueOf(r.get("TOTAL"))
                ))
                .toList();

        byte[] pdfBytes = reportePdfService.generarPdfTabla(titulo, columnas, filas);

        String disposicion = download
                ? "attachment; filename=\"basico-01.pdf\""
                : "inline; filename=\"basico-01.pdf\"";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion)
                .body(pdfBytes);
    }
}
